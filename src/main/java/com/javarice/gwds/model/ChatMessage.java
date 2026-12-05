package com.javarice.gwds.model;

import java.time.LocalDateTime;

/**
 * Direct message between two platform users within the role-scoped chat matrix:
 * Supplier <-> Administrator, Supplier <-> Client (Customer), Supplier <-> Rider,
 * and Client (Customer) <-> Rider.
 */
public class ChatMessage implements Identifiable {

    private int messageId;
    private User sender;
    private User recipient;
    private String body = "";
    private LocalDateTime sentAt = LocalDateTime.now();
    private boolean read;

    @Override
    public int getId() {
        return messageId;
    }

    @Override
    public void setId(int id) {
        this.messageId = id;
    }

    public User getSender() {
        return sender;
    }

    public void setSender(User sender) {
        this.sender = sender;
    }

    public User getRecipient() {
        return recipient;
    }

    public void setRecipient(User recipient) {
        this.recipient = recipient;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body == null ? "" : body;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public void setSentAt(LocalDateTime sentAt) {
        this.sentAt = sentAt;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }

    public boolean involves(User user) {
        if (user == null) {
            return false;
        }
        int id = user.getId();
        return (sender != null && sender.getId() == id)
                || (recipient != null && recipient.getId() == id);
    }

    public boolean isBetween(User a, User b) {
        if (a == null || b == null || sender == null || recipient == null) {
            return false;
        }
        int aid = a.getId();
        int bid = b.getId();
        int sid = sender.getId();
        int rid = recipient.getId();
        return (sid == aid && rid == bid) || (sid == bid && rid == aid);
    }

    public User otherParty(User self) {
        if (self == null) {
            return null;
        }
        if (sender != null && sender.getId() == self.getId()) {
            return recipient;
        }
        if (recipient != null && recipient.getId() == self.getId()) {
            return sender;
        }
        return null;
    }
}
