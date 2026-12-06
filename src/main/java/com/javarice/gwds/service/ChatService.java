package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.ChatMessage;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.User;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Role-scoped direct chat & supplier escalation service.
 * <p>
 * Allowed communication channels (bidirectional):
 * <ul>
 *   <li>Supplier &harr; Administrator (escalating platform/operational problems to the overseer)</li>
 *   <li>Supplier &harr; Client (Customer)</li>
 *   <li>Supplier &harr; Rider</li>
 *   <li>Client (Customer) &harr; Rider</li>
 * </ul>
 */
public class ChatService {

    private final DataStore store;
    private final RoleGuard guard = new RoleGuard();

    public ChatService(DataStore store) {
        this.store = store;
    }

    void configureGuard(java.util.function.Supplier<User> user, java.util.function.BooleanSupplier strict) {
        guard.configure(user, strict);
    }

    /** True only when {@code a} and {@code b} are distinct users in one of the four permitted pairs. */
    public static boolean canContact(User a, User b) {
        if (a == null || b == null || a.getId() == b.getId()) {
            return false;
        }
        return (a instanceof Supplier && (b instanceof Administrator || b instanceof Customer || b instanceof Rider))
                || (b instanceof Supplier && (a instanceof Administrator || a instanceof Customer || a instanceof Rider))
                || (a instanceof Customer && b instanceof Rider)
                || (a instanceof Rider && b instanceof Customer);
    }

    /** Role filter labels available for {@code self} in the chat contacts filter. */
    public List<String> allowedRoleFilters(User self) {
        if (self instanceof Administrator) {
            return List.of("All Contacts", "Suppliers");
        }
        if (self instanceof Supplier) {
            return List.of("All Contacts", "Administrators", "Clients", "Riders");
        }
        if (self instanceof Customer) {
            return List.of("All Contacts", "Suppliers", "Riders");
        }
        if (self instanceof Rider) {
            return List.of("All Contacts", "Suppliers", "Clients");
        }
        return List.of("All Contacts");
    }

    public static boolean matchesRoleFilter(User peer, String filter) {
        if (filter == null || filter.equals("All Contacts")) {
            return true;
        }
        return switch (filter) {
            case "Administrators" -> peer instanceof Administrator;
            case "Suppliers" -> peer instanceof Supplier;
            case "Clients" -> peer instanceof Customer;
            case "Riders" -> peer instanceof Rider;
            default -> true;
        };
    }

    /** All contacts {@code self} is allowed to message, ordered by recent activity then role and name. */
    public List<User> contactsFor(User self) {
        if (self == null) {
            return List.of();
        }
        List<User> list = new ArrayList<>();
        for (User u : store.allUsers()) {
            if (canContact(self, u) && !"Walk-in Customer".equalsIgnoreCase(u.getFullName())) {
                list.add(u);
            }
        }
        list.sort((a, b) -> {
            ChatMessage la = lastMessageBetween(self, a);
            ChatMessage lb = lastMessageBetween(self, b);
            if (la != null && lb != null) {
                int cmp = lb.getSentAt().compareTo(la.getSentAt());
                if (cmp != 0) {
                    return cmp;
                }
            } else if (la != null) {
                return -1;
            } else if (lb != null) {
                return 1;
            }
            int ra = rolePriority(a);
            int rb = rolePriority(b);
            if (ra != rb) {
                return Integer.compare(ra, rb);
            }
            return displayName(a).compareToIgnoreCase(displayName(b));
        });
        return list;
    }

    private static int rolePriority(User u) {
        if (u instanceof Administrator) {
            return 0;
        }
        if (u instanceof Supplier) {
            return 1;
        }
        if (u instanceof Customer) {
            return 2;
        }
        if (u instanceof Rider) {
            return 3;
        }
        return 4;
    }

    /** Chronological message history between {@code self} and {@code peer}. */
    public List<ChatMessage> conversation(User self, User peer) throws ValidationException {
        guard.requireSelf(self, "You can only view your own chat conversations.");
        requireAllowedPair(self, peer);
        List<ChatMessage> out = new ArrayList<>();
        for (ChatMessage m : store.chatMessages().findAll()) {
            if (m.isBetween(self, peer)) {
                out.add(m);
            }
        }
        out.sort(Comparator.comparing(ChatMessage::getSentAt).thenComparingInt(ChatMessage::getId));
        return out;
    }

    public ChatMessage lastMessageBetween(User a, User b) {
        ChatMessage latest = null;
        for (ChatMessage m : store.chatMessages().findAll()) {
            if (m.isBetween(a, b)) {
                if (latest == null
                        || m.getSentAt().isAfter(latest.getSentAt())
                        || (m.getSentAt().equals(latest.getSentAt()) && m.getId() > latest.getId())) {
                    latest = m;
                }
            }
        }
        return latest;
    }

    public int unreadCount(User reader, User peer) {
        if (reader == null || peer == null) {
            return 0;
        }
        int count = 0;
        for (ChatMessage m : store.chatMessages().findAll()) {
            if (!m.isRead()
                    && m.getRecipient() != null && m.getRecipient().getId() == reader.getId()
                    && m.getSender() != null && m.getSender().getId() == peer.getId()) {
                count++;
            }
        }
        return count;
    }

    public int totalUnreadCount(User reader) {
        if (reader == null) {
            return 0;
        }
        int count = 0;
        for (ChatMessage m : store.chatMessages().findAll()) {
            if (!m.isRead()
                    && m.getRecipient() != null && m.getRecipient().getId() == reader.getId()
                    && canContact(reader, m.getSender())) {
                count++;
            }
        }
        return count;
    }

    /** Marks incoming unread messages from {@code peer} to {@code reader} as read. */
    public int markConversationRead(User reader, User peer) throws ValidationException {
        guard.requireSelf(reader, "You can only mark your own messages as read.");
        if (reader == null || peer == null || !canContact(reader, peer)) {
            return 0;
        }
        return Tx.run(store, () -> {
            int marked = 0;
            for (ChatMessage m : store.chatMessages().findAll()) {
                if (!m.isRead()
                        && m.getRecipient() != null && m.getRecipient().getId() == reader.getId()
                        && m.getSender() != null && m.getSender().getId() == peer.getId()) {
                    m.setRead(true);
                    marked++;
                }
            }
            return marked;
        });
    }

    /** Sends a direct message if the role pair is permitted and persists it immediately. */
    public ChatMessage send(User sender, User recipient, String body) throws ValidationException {
        return sendAt(sender, recipient, body, LocalDateTime.now());
    }

    public ChatMessage sendAt(User sender, User recipient, String body, LocalDateTime timestamp) throws ValidationException {
        guard.requireSelf(sender, "You can only send chat messages from your own signed-in account.");
        requireAllowedPair(sender, recipient);
        String clean = Validators.requireText(body, "Message", 1000);
        return Tx.run(store, () -> {
            ChatMessage m = new ChatMessage();
            m.setSender(sender);
            m.setRecipient(recipient);
            m.setBody(clean);
            m.setSentAt(timestamp == null ? LocalDateTime.now() : timestamp);
            m.setRead(false);
            return store.chatMessages().insert(m);
        });
    }

    private void requireAllowedPair(User a, User b) throws ValidationException {
        Validators.require(a != null && b != null, "Select both sender and recipient.");
        Validators.require(a.getId() != b.getId(), "You cannot open a chat conversation with yourself.");
        Validators.require(canContact(a, b),
                roleLabel(a) + " accounts cannot message " + roleLabel(b)
                        + " accounts. Direct chat supports Supplier ↔ Admin, Supplier ↔ Client, Supplier ↔ Rider, and Client ↔ Rider.");
    }

    public static String displayName(User u) {
        if (u instanceof Supplier s) {
            return s.getCompanyName() == null || s.getCompanyName().isBlank() ? s.getFullName() : s.getCompanyName();
        }
        return u == null ? "" : Objects.toString(u.getFullName(), "");
    }

    public static String roleLabel(User u) {
        if (u instanceof Administrator) {
            return "Administrator";
        }
        if (u instanceof Supplier) {
            return "Supplier";
        }
        if (u instanceof Customer) {
            return "Client";
        }
        if (u instanceof Rider) {
            return "Rider";
        }
        return u == null ? "" : u.getRole();
    }

    public static String subtitle(User u) {
        if (u instanceof Administrator a) {
            return a.getAdminLevel() + " • Platform Overseer";
        }
        if (u instanceof Supplier s) {
            return "Supplier • " + s.getCategory();
        }
        if (u instanceof Customer c) {
            String storeLabel = c.getStoreName() == null || c.getStoreName().isBlank() ? c.getBusinessName() : c.getStoreName();
            if (storeLabel != null && !storeLabel.isBlank()) {
                return "Client • " + storeLabel;
            }
            return "Client • " + c.getMembershipStatus();
        }
        if (u instanceof Rider r) {
            String v = r.getVehicleType().isBlank() ? r.getVehicle() : r.getVehicleType() + " (" + r.getPlateNumber() + ")";
            return "Rider • " + r.getStatus() + (v.isBlank() ? "" : " • " + v);
        }
        return "";
    }

    public static String channelLabel(User self, User peer) {
        if ((self instanceof Supplier && peer instanceof Administrator)
                || (self instanceof Administrator && peer instanceof Supplier)) {
            return "Supplier ↔ Admin Escalation Channel";
        }
        if ((self instanceof Supplier && peer instanceof Customer)
                || (self instanceof Customer && peer instanceof Supplier)) {
            return "Supplier ↔ Client Direct Channel";
        }
        if ((self instanceof Supplier && peer instanceof Rider)
                || (self instanceof Rider && peer instanceof Supplier)) {
            return "Supplier ↔ Rider Dispatch Channel";
        }
        if ((self instanceof Customer && peer instanceof Rider)
                || (self instanceof Rider && peer instanceof Customer)) {
            return "Client ↔ Rider Delivery Channel";
        }
        return "Direct Channel";
    }
}
