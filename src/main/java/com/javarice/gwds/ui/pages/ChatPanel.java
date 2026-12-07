package com.javarice.gwds.ui.pages;

import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.ChatMessage;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.User;
import com.javarice.gwds.service.ChatService;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.common.Refreshable;
import com.javarice.gwds.ui.components.Card;
import com.javarice.gwds.ui.components.Glyphs;
import com.javarice.gwds.ui.components.Logos;
import com.javarice.gwds.ui.components.ModernTextField;
import com.javarice.gwds.ui.components.PrimaryButton;
import com.javarice.gwds.ui.components.RoundedPanel;
import com.javarice.gwds.ui.components.SearchField;
import com.javarice.gwds.ui.components.StatusBadge;
import com.javarice.gwds.ui.components.Toast;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.ui.theme.ThemePalette;
import com.javarice.gwds.ui.theme.ThemeTypography;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Role-scoped direct messaging &amp; supplier escalation workspace:
 * <ul>
 *   <li>Supplier &harr; Admin (escalate problems to Platform Overseer)</li>
 *   <li>Supplier &harr; Client</li>
 *   <li>Supplier &harr; Rider</li>
 *   <li>Client &harr; Rider</li>
 * </ul>
 */
public class ChatPanel extends JPanel implements Refreshable, Theme.Themed {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("MMM d, h:mm a");

    private final Services services;
    private final java.util.function.Supplier<User> selfProvider;

    private final SearchField search = new SearchField("Search contacts...");
    private final JComboBox<String> roleFilter = new JComboBox<>();
    private final ScrollableColumn contactsList = new ScrollableColumn();

    private final AvatarHeaderBadge peerAvatar = new AvatarHeaderBadge();
    private final JLabel peerName = new JLabel("Select a conversation");
    private final JLabel peerMeta = new JLabel("Choose a permitted contact on the left.");
    private final StatusBadge peerRoleBadge = new StatusBadge();
    private final JLabel channelLabel = new JLabel(" ");

    private final ScrollableColumn thread = new ScrollableColumn();
    private final JScrollPane threadScroll;
    private final JPanel convHeader;
    private final JPanel composer;
    private final ModernTextField input = new ModernTextField("");
    private final PrimaryButton sendButton = new PrimaryButton("Send Message");

    private final Timer pollTimer;
    private User selectedPeer;
    private int lastRenderedCount = -1;
    private int lastSelectedPeerId = -1;

    public ChatPanel(Services services, User self) {
        this(services, () -> self);
    }

    public ChatPanel(Services services, java.util.function.Supplier<User> selfProvider) {
        this.services = services;
        this.selfProvider = selfProvider;

        setLayout(new BorderLayout(0, 14));
        setOpaque(false);
        setBorder(new EmptyBorder(22, Theme.SPACE_XL, 18, Theme.SPACE_XL));

        User self = self();

        // ---- header
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = new JLabel(self instanceof Administrator ? "Supplier Escalations & Messages" : "Messages & Support");
        title.setFont(Theme.display(28));
        title.setForeground(Theme.text());
        JLabel desc = new JLabel(headerSubtitle(self));
        desc.setFont(Theme.font(Font.PLAIN, 13));
        desc.setForeground(Theme.muted());
        titles.add(title);
        titles.add(Box.createVerticalStrut(3));
        titles.add(desc);
        header.add(titles, BorderLayout.CENTER);

        // ---- left contacts card
        Card contactsCard = new Card(new BorderLayout(0, 12), 16);
        contactsCard.setAccentBar(Theme::brand);
        contactsCard.setPreferredSize(new Dimension(340, 500));

        JPanel contactsTop = new JPanel();
        contactsTop.setOpaque(false);
        contactsTop.setLayout(new BoxLayout(contactsTop, BoxLayout.Y_AXIS));
        JLabel contactsTitle = new JLabel("Direct Contacts");
        contactsTitle.setFont(Theme.font(Font.BOLD, 15));
        contactsTitle.setForeground(Theme.text());
        contactsTitle.setAlignmentX(LEFT_ALIGNMENT);
        search.setName("chat.search");
        search.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        search.setAlignmentX(LEFT_ALIGNMENT);

        for (String opt : services.chat.allowedRoleFilters(self)) {
            roleFilter.addItem(opt);
        }
        roleFilter.setName("chat.roleFilter");
        roleFilter.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        roleFilter.setAlignmentX(LEFT_ALIGNMENT);
        roleFilter.setVisible(roleFilter.getItemCount() > 2);

        contactsTop.add(contactsTitle);
        contactsTop.add(Box.createVerticalStrut(10));
        contactsTop.add(search);
        if (roleFilter.getItemCount() > 2) {
            contactsTop.add(Box.createVerticalStrut(8));
            contactsTop.add(roleFilter);
        }

        contactsList.setName("chat.contacts");
        contactsList.setOpaque(false);
        contactsList.setLayout(new BoxLayout(contactsList, BoxLayout.Y_AXIS));
        JScrollPane contactsScroll = new JScrollPane(contactsList);
        Theme.stripScrollPaneChrome(contactsScroll);
        contactsScroll.getVerticalScrollBar().setUnitIncrement(18);
        contactsScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

        contactsCard.add(contactsTop, BorderLayout.NORTH);
        contactsCard.add(contactsScroll, BorderLayout.CENTER);

        // ---- right conversation card
        Card chatCard = new Card(new BorderLayout(0, 0), 0);
        chatCard.setAccentBar(Theme.ACCENT);

        convHeader = new JPanel(new BorderLayout(12, 0));
        convHeader.setOpaque(false);
        convHeader.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.border()),
                new EmptyBorder(16, 20, 14, 20)));

        peerAvatar.setPreferredSize(new Dimension(42, 42));
        JPanel peerText = new JPanel();
        peerText.setOpaque(false);
        peerText.setLayout(new BoxLayout(peerText, BoxLayout.Y_AXIS));
        peerName.setName("chat.peerName");
        peerName.setFont(Theme.font(Font.BOLD, 16));
        peerName.setForeground(Theme.text());
        peerMeta.setFont(Theme.font(Font.PLAIN, 12));
        peerMeta.setForeground(Theme.muted());
        peerText.add(peerName);
        peerText.add(Box.createVerticalStrut(2));
        peerText.add(peerMeta);

        JPanel peerBadges = new JPanel();
        peerBadges.setOpaque(false);
        peerBadges.setLayout(new BoxLayout(peerBadges, BoxLayout.Y_AXIS));
        peerRoleBadge.setName("chat.peerRole");
        peerRoleBadge.setAlignmentX(RIGHT_ALIGNMENT);
        channelLabel.setName("chat.channelBadge");
        channelLabel.setFont(Theme.font(Font.BOLD, 11));
        channelLabel.setForeground(Theme.brand());
        channelLabel.setAlignmentX(RIGHT_ALIGNMENT);
        peerBadges.add(peerRoleBadge);
        peerBadges.add(Box.createVerticalStrut(4));
        peerBadges.add(channelLabel);

        convHeader.add(peerAvatar, BorderLayout.WEST);
        convHeader.add(peerText, BorderLayout.CENTER);
        convHeader.add(peerBadges, BorderLayout.EAST);

        thread.setName("chat.thread");
        thread.setOpaque(true);
        thread.setBackground(Theme.canvas());
        thread.setLayout(new BoxLayout(thread, BoxLayout.Y_AXIS));
        thread.setBorder(new EmptyBorder(16, 20, 16, 20));
        threadScroll = new JScrollPane(thread);
        Theme.stripScrollPaneChrome(threadScroll);
        threadScroll.setOpaque(true);
        threadScroll.setBackground(Theme.canvas());
        threadScroll.getViewport().setOpaque(true);
        threadScroll.getViewport().setBackground(Theme.canvas());
        threadScroll.getVerticalScrollBar().setUnitIncrement(20);
        threadScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

        composer = new JPanel(new BorderLayout(10, 0));
        composer.setOpaque(true);
        composer.setBackground(Theme.surface());
        composer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.border()),
                new EmptyBorder(14, 20, 14, 20)));
        input.setName("chat.input");
        input.setPlaceholder("Type a message and press Enter to send...");
        input.setPreferredSize(new Dimension(200, 42));
        sendButton.setName("chat.send");
        sendButton.setIcon(Glyphs.of("chat", ThemePalette.INK, 15));
        composer.add(input, BorderLayout.CENTER);
        composer.add(sendButton, BorderLayout.EAST);

        chatCard.add(convHeader, BorderLayout.NORTH);
        chatCard.add(threadScroll, BorderLayout.CENTER);
        chatCard.add(composer, BorderLayout.SOUTH);

        // ---- split workspace
        JPanel split = new JPanel(new GridBagLayout());
        split.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1;
        gbc.gridx = 0;
        gbc.weightx = 0.0;
        gbc.insets = new Insets(0, 0, 0, Theme.SPACE_MD);
        split.add(contactsCard, gbc);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(0, 0, 0, 0);
        split.add(chatCard, gbc);

        add(header, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);

        pollTimer = new Timer(4000, e -> {
            if (isShowing()) {
                com.javarice.gwds.ui.common.UiAsync.syncAndRefresh(services, () -> {
                    if (isShowing()) {
                        refresh();
                    }
                });
            }
        });

        wireEvents();
        refresh();
    }

    private User self() {
        return selfProvider.get();
    }

    private static String headerSubtitle(User self) {
        if (self instanceof Administrator) {
            return "Platform oversight inbox — communicate directly with Suppliers when operational issues arise.";
        }
        if (self instanceof com.javarice.gwds.model.Supplier) {
            return "Contact Platform Admin for escalations, or message Clients and Riders directly.";
        }
        if (self instanceof Customer) {
            return "Message Suppliers directly about products & orders, or coordinate delivery with your Rider.";
        }
        if (self instanceof Rider) {
            return "Coordinate order pickups with Suppliers and delivery drop-offs with Clients.";
        }
        return "Role-scoped direct messaging.";
    }

    private void wireEvents() {
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                rebuildContacts();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                rebuildContacts();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                rebuildContacts();
            }
        });
        roleFilter.addActionListener(e -> rebuildContacts());
        sendButton.addActionListener(e -> sendMessage());
        input.addActionListener(e -> sendMessage());
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if (!pollTimer.isRunning()) {
            pollTimer.start();
        }
    }

    @Override
    public void removeNotify() {
        pollTimer.stop();
        super.removeNotify();
    }

    public void selectContact(User peer) {
        if (peer == null || !ChatService.canContact(self(), peer)) {
            return;
        }
        selectedPeer = peer;
        com.javarice.gwds.ui.common.UiAsync.run(this, services.savesToDatabase(),
                () -> {
                    services.chat.markConversationRead(self(), selectedPeer);
                    return null;
                },
                ignored -> {
                    lastRenderedCount = -1;
                    rebuildContacts();
                    renderConversation(true);
                },
                ignored -> {
                    lastRenderedCount = -1;
                    rebuildContacts();
                    renderConversation(true);
                },
                null);
    }

    private void sendMessage() {
        User self = self();
        if (selectedPeer == null) {
            Toast.info(this, "Select a contact on the left before sending a message.");
            return;
        }
        String text = input.getText().trim();
        if (text.isEmpty()) {
            input.requestFocusInWindow();
            return;
        }
        User targetPeer = selectedPeer;
        com.javarice.gwds.ui.common.UiAsync.run(this, services.savesToDatabase(),
                () -> services.chat.send(self, targetPeer, text),
                sent -> {
                    input.setText("");
                    lastRenderedCount = -1;
                    rebuildContacts();
                    renderConversation(true);
                    input.requestFocusInWindow();
                },
                ex -> Toast.error(this, ex.getMessage()),
                null,
                sendButton, input);
    }

    @Override
    public void refreshTheme() {
        convHeader.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.border()),
                new EmptyBorder(16, 20, 14, 20)));
        thread.setBackground(Theme.canvas());
        threadScroll.getViewport().setBackground(Theme.canvas());
        composer.setBackground(Theme.surface());
        composer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.border()),
                new EmptyBorder(14, 20, 14, 20)));
        channelLabel.setForeground(Theme.brand());
        lastRenderedCount = -1;
        rebuildContacts();
        renderConversation(false);
    }

    /** Opens a specific peer conversation and optionally prefills the message composer. */
    public void openConversation(User peer, String prefillMessage) {
        if (peer == null) {
            return;
        }
        search.setText("");
        if (roleFilter.getItemCount() > 0) {
            roleFilter.setSelectedIndex(0);
        }
        selectContact(peer);
        if (prefillMessage != null && !prefillMessage.isBlank()) {
            input.setText(prefillMessage);
            input.requestFocusInWindow();
        }
    }

    @Override
    public void refresh() {
        User self = self();
        List<User> all = services.chat.contactsFor(self);
        boolean peerValid = selectedPeer != null && ChatService.canContact(self, selectedPeer)
                && all.stream().anyMatch(u -> u.getId() == selectedPeer.getId());
        if (!peerValid) {
            selectedPeer = all.isEmpty() ? null : all.get(0);
        }
        User peerToRead = selectedPeer;
        if (peerToRead != null && services.chat.unreadCount(self, peerToRead) > 0) {
            com.javarice.gwds.ui.common.UiAsync.run(this, services.savesToDatabase(),
                    () -> services.chat.markConversationRead(self, peerToRead),
                    marked -> {
                        if (marked != null && marked > 0) {
                            rebuildContacts();
                            if (SwingUtilities.getWindowAncestor(this) instanceof com.javarice.gwds.ui.ConsoleFrame cf) {
                                cf.refreshBadges();
                            }
                        }
                    },
                    ignored -> { },
                    ignored -> { });
        }
        rebuildContacts();
        renderConversation(false);
    }

    private void rebuildContacts() {
        User self = self();
        String q = search.getText().trim().toLowerCase();
        String roleOpt = (String) roleFilter.getSelectedItem();

        List<User> contacts = services.chat.contactsFor(self);
        List<User> filtered = new ArrayList<>();
        for (User u : contacts) {
            if (!ChatService.matchesRoleFilter(u, roleOpt)) {
                continue;
            }
            if (!q.isEmpty()) {
                String hay = (ChatService.displayName(u) + " " + ChatService.subtitle(u) + " "
                        + ChatService.roleLabel(u)).toLowerCase();
                if (!hay.contains(q)) {
                    continue;
                }
            }
            filtered.add(u);
        }

        contactsList.removeAll();
        if (filtered.isEmpty()) {
            JLabel none = new JLabel("No matching contacts.");
            none.setFont(Theme.font(Font.PLAIN, 13));
            none.setForeground(Theme.muted());
            none.setBorder(new EmptyBorder(20, 8, 20, 8));
            contactsList.add(none);
        } else {
            for (User u : filtered) {
                contactsList.add(contactRow(self, u));
                contactsList.add(Box.createVerticalStrut(6));
            }
        }
        contactsList.revalidate();
        contactsList.repaint();
    }

    private JComponent contactRow(User self, User peer) {
        boolean active = selectedPeer != null && selectedPeer.getId() == peer.getId();
        ChatMessage last = services.chat.lastMessageBetween(self, peer);
        int unread = services.chat.unreadCount(self, peer);

        RoundedPanel row = new RoundedPanel(new BorderLayout(10, 0),
                active ? Theme.goldWash() : Theme.surface(),
                active ? Theme.ACCENT : Theme.border(),
                Theme.ARC_CONTROL, 10);
        row.setName("chat.contact." + peer.getId());
        row.setFocusable(true);
        row.getAccessibleContext().setAccessibleName(ChatService.displayName(peer) + ", " + ChatService.roleLabel(peer));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));
        row.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER
                        || e.getKeyCode() == java.awt.event.KeyEvent.VK_SPACE) {
                    selectContact(peer);
                }
            }
        });

        JComponent avatar = new AvatarDot(Logos.initials(ChatService.displayName(peer)), peer);
        JPanel mid = new JPanel();
        mid.setOpaque(false);
        mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));

        JPanel topLine = new JPanel(new BorderLayout(6, 0));
        topLine.setOpaque(false);
        JLabel name = new JLabel(ChatService.displayName(peer));
        name.setFont(Theme.font(Font.BOLD, 13));
        name.setForeground(Theme.text());
        topLine.add(name, BorderLayout.CENTER);
        if (unread > 0) {
            topLine.add(new UnreadPill(unread), BorderLayout.EAST);
        } else {
            JLabel roleTag = new JLabel(ChatService.roleLabel(peer));
            roleTag.setFont(Theme.font(Font.BOLD, 10));
            roleTag.setForeground(roleTint(peer));
            topLine.add(roleTag, BorderLayout.EAST);
        }

        String subText = last != null
                ? ((last.getSender().getId() == self.getId() ? "You: " : "") + last.getBody())
                : ChatService.subtitle(peer);
        if (subText.length() > 38) {
            subText = subText.substring(0, 37) + "…";
        }
        JLabel sub = new JLabel(subText);
        sub.setFont(Theme.font(unread > 0 ? Font.BOLD : Font.PLAIN, 11));
        sub.setForeground(unread > 0 ? Theme.text() : Theme.muted());

        mid.add(topLine);
        mid.add(Box.createVerticalStrut(3));
        mid.add(sub);

        row.add(avatar, BorderLayout.WEST);
        row.add(mid, BorderLayout.CENTER);
        row.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                selectContact(peer);
            }
        });
        return row;
    }

    private void renderConversation(boolean forceScrollBottom) {
        User self = self();
        if (selectedPeer == null) {
            peerAvatar.setUser(null);
            peerName.setText("No available contacts");
            peerMeta.setText("No permitted chat contacts exist yet.");
            peerRoleBadge.setText("");
            channelLabel.setText("");
            input.setEnabled(false);
            sendButton.setEnabled(false);
            thread.removeAll();
            thread.revalidate();
            thread.repaint();
            return;
        }

        input.setEnabled(true);
        sendButton.setEnabled(true);
        input.setPlaceholder("Message " + ChatService.displayName(selectedPeer) + "…");

        peerAvatar.setUser(selectedPeer);
        peerName.setText(ChatService.displayName(selectedPeer));
        peerMeta.setText(ChatService.subtitle(selectedPeer));
        peerRoleBadge.setText(ChatService.roleLabel(selectedPeer));
        channelLabel.setText(ChatService.channelLabel(self, selectedPeer));

        List<ChatMessage> msgs;
        try {
            msgs = services.chat.conversation(self, selectedPeer);
        } catch (ValidationException ex) {
            msgs = List.of();
        }

        if (!forceScrollBottom && lastSelectedPeerId == selectedPeer.getId() && lastRenderedCount == msgs.size()) {
            return;
        }
        lastSelectedPeerId = selectedPeer.getId();
        lastRenderedCount = msgs.size();

        thread.removeAll();
        if (msgs.isEmpty()) {
            JPanel empty = new JPanel();
            empty.setOpaque(false);
            empty.setLayout(new BoxLayout(empty, BoxLayout.Y_AXIS));
            empty.setBorder(new EmptyBorder(48, 24, 48, 24));
            JLabel t = new JLabel("Start a conversation with " + ChatService.displayName(selectedPeer));
            t.setFont(Theme.font(Font.BOLD, 15));
            t.setForeground(Theme.text());
            t.setAlignmentX(CENTER_ALIGNMENT);
            JLabel sub = new JLabel(ChatService.channelLabel(self, selectedPeer) + " • Messages are saved in Grovia.");
            sub.setFont(Theme.font(Font.PLAIN, 12));
            sub.setForeground(Theme.muted());
            sub.setAlignmentX(CENTER_ALIGNMENT);
            empty.add(t);
            empty.add(Box.createVerticalStrut(4));
            empty.add(sub);
            thread.add(empty);
        } else {
            for (ChatMessage m : msgs) {
                boolean mine = m.getSender() != null && m.getSender().getId() == self.getId();
                thread.add(messageBubble(m, mine));
                thread.add(Box.createVerticalStrut(10));
            }
        }
        thread.revalidate();
        thread.repaint();

        SwingUtilities.invokeLater(() -> {
            JScrollBar bar = threadScroll.getVerticalScrollBar();
            bar.setValue(bar.getMaximum());
        });
    }

    private static JComponent messageBubble(ChatMessage m, boolean mine) {
        JPanel line = new JPanel(new BorderLayout());
        line.setOpaque(false);
        line.setAlignmentX(LEFT_ALIGNMENT);

        Bubble bubble = new Bubble(mine);
        bubble.setLayout(new BoxLayout(bubble, BoxLayout.Y_AXIS));
        bubble.setBorder(new EmptyBorder(10, 14, 10, 14));

        if (!mine) {
            JLabel sender = new JLabel(ChatService.displayName(m.getSender()));
            sender.setFont(Theme.font(Font.BOLD, 11));
            sender.setForeground(Theme.brand());
            sender.setAlignmentX(LEFT_ALIGNMENT);
            bubble.add(sender);
            bubble.add(Box.createVerticalStrut(3));
        }

        String raw = m.getBody();
        String escaped = ToastEscape.escape(raw).replace("\n", "<br>");
        String html = raw.length() > 54
                ? "<html><body style='width:360px'>" + escaped + "</body></html>"
                : "<html>" + escaped + "</html>";
        JLabel body = new JLabel(html);
        body.setFont(Theme.font(Font.PLAIN, 13));
        body.setForeground(mine ? Color.WHITE : Theme.text());
        body.setAlignmentX(LEFT_ALIGNMENT);
        bubble.add(body);
        bubble.add(Box.createVerticalStrut(4));

        JLabel time = new JLabel(m.getSentAt() == null ? "" : m.getSentAt().format(TIME_FMT));
        time.setFont(Theme.font(Font.PLAIN, 10));
        time.setForeground(mine ? ThemePalette.ON_DARK_MUTED : Theme.muted());
        time.setAlignmentX(LEFT_ALIGNMENT);
        bubble.add(time);

        line.add(bubble, mine ? BorderLayout.EAST : BorderLayout.WEST);
        line.setMaximumSize(new Dimension(Integer.MAX_VALUE, line.getPreferredSize().height + 2));
        return line;
    }

    private static Color roleTint(User u) {
        if (u instanceof Administrator) {
            return Theme.brand();
        }
        if (u instanceof com.javarice.gwds.model.Supplier) {
            return Theme.isDark() ? Theme.CHAMPAGNE : ThemePalette.AMBER_TEXT;
        }
        if (u instanceof Customer) {
            return Theme.successText();
        }
        if (u instanceof Rider) {
            return Theme.infoText();
        }
        return Theme.muted();
    }

    private static final class AvatarHeaderBadge extends JComponent {
        private User user;

        AvatarHeaderBadge() {
            setPreferredSize(new Dimension(42, 42));
        }

        void setUser(User user) {
            this.user = user;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (user == null) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            ThemeTypography.smooth(g2);
            String initials = Logos.initials(ChatService.displayName(user));
            if (user instanceof com.javarice.gwds.model.Supplier) {
                g2.setPaint(new GradientPaint(0, 0, Theme.ACCENT, 40, 40, Theme.ACCENT_HOVER));
                g2.fillOval(1, 1, 40, 40);
                g2.setColor(ThemePalette.INK);
            } else {
                g2.setPaint(new GradientPaint(0, 0, Theme.MIDNIGHT, 40, 40, Theme.BRAND));
                g2.fillOval(1, 1, 40, 40);
                g2.setColor(Theme.CHAMPAGNE);
            }
            g2.setFont(Theme.font(Font.BOLD, 14));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(initials, 1 + (40 - fm.stringWidth(initials)) / 2,
                    1 + (40 - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    private static final class AvatarDot extends JComponent {
        private final String initials;
        private final User user;

        AvatarDot(String initials, User user) {
            this.initials = initials;
            this.user = user;
            setPreferredSize(new Dimension(36, 36));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ThemeTypography.smooth(g2);
            if (user instanceof com.javarice.gwds.model.Supplier) {
                g2.setPaint(new GradientPaint(0, 0, Theme.ACCENT, 36, 36, Theme.ACCENT_HOVER));
                g2.fillOval(0, 2, 34, 34);
                g2.setColor(ThemePalette.INK);
            } else {
                g2.setPaint(new GradientPaint(0, 0, Theme.MIDNIGHT, 36, 36, Theme.BRAND));
                g2.fillOval(0, 2, 34, 34);
                g2.setColor(Theme.CHAMPAGNE);
            }
            g2.setFont(Theme.font(Font.BOLD, 12));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(initials, (34 - fm.stringWidth(initials)) / 2, 2 + (34 - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    private static final class UnreadPill extends JComponent {
        private final String text;

        UnreadPill(int count) {
            this.text = String.valueOf(count);
            setFont(Theme.font(Font.BOLD, 10));
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(Math.max(18, getFontMetrics(getFont()).stringWidth(text) + 10), 18);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ThemeTypography.smooth(g2);
            g2.setColor(Theme.ACCENT);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
            g2.setColor(ThemePalette.INK);
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, (getWidth() - fm.stringWidth(text)) / 2, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    private static final class Bubble extends JPanel {
        private final boolean mine;

        Bubble(boolean mine) {
            this.mine = mine;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ThemeTypography.smooth(g2);
            RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, 16, 16);
            if (mine) {
                g2.setPaint(new GradientPaint(0, 0,
                        Theme.isDark() ? ThemePalette.SAPPHIRE_NAVY : Theme.MIDNIGHT,
                        getWidth(), getHeight(),
                        Theme.isDark() ? ThemePalette.COBALT_SLATE : Theme.BRAND));
                g2.fill(shape);
                if (Theme.isDark()) {
                    g2.setColor(ThemePalette.withAlpha(Theme.CHAMPAGNE, 75));
                    g2.draw(shape);
                }
            } else {
                g2.setColor(Theme.surface());
                g2.fill(shape);
                g2.setColor(Theme.border());
                g2.draw(shape);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class ScrollableColumn extends JPanel implements Scrollable {
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) {
            return 20;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
            return r.height - 40;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private static final class ToastEscape {
        static String escape(String s) {
            return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }
    }

    // ---- accessors for automated UI verification
    public SearchField getSearchField() {
        return search;
    }

    public JComboBox<String> getRoleFilter() {
        return roleFilter;
    }

    public ModernTextField getMessageInput() {
        return input;
    }

    public PrimaryButton getSendButton() {
        return sendButton;
    }

    public User getSelectedPeer() {
        return selectedPeer;
    }
}
