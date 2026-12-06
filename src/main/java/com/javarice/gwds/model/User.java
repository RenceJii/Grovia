package com.javarice.gwds.model;

/**
 * Base class of every person in the system (class diagram: User).
 * Customer, Supplier and Administrator inherit from it (generalization).
 */
public abstract class User implements Identifiable {

    private int userId;
    private String fullName = "";
    private String email = "";
    /** Optional Gmail address linked to this account. */
    private String gmailAddress = "";
    /** Sign-in name; empty when this user has no login. */
    private String username = "";
    /** PBKDF2-HMAC-SHA256 hash of the password; the plaintext password is never stored. */
    private String passwordHash = "";

    protected User() {
    }

    /** The role attribute of the class diagram; each subclass reports its own role. */
    public abstract String getRole();

    /**
     * login(): boolean of the class diagram. True when the username (ignoring case and spaces)
     * and the password match this user's credentials; always false for a user without a login.
     */
    public boolean login(String enteredUsername, String enteredPassword) {
        // the slow hash is computed only for the account whose username matches
        return hasUsername(enteredUsername) && PasswordHash.verify(enteredPassword, passwordHash);
    }

    /** Usernames ignore case and surrounding spaces; false for a user without a login. */
    public boolean hasUsername(String enteredUsername) {
        return !username.isEmpty() && enteredUsername != null && username.equalsIgnoreCase(enteredUsername.trim());
    }

    /** Gives this user a login; only a salted PBKDF2 hash of the password is kept (see PasswordHash). */
    public void setCredentials(String username, String password) {
        this.username = username == null ? "" : username.trim();
        this.passwordHash = password == null ? "" : PasswordHash.hash(password);
    }

    /** Loading from the database: the stored username and hash, exactly as saved. */
    public void restoreCredentials(String username, String passwordHash) {
        this.username = username == null ? "" : username;
        this.passwordHash = passwordHash == null ? "" : passwordHash;
    }

    public String getUsername() {
        return username;
    }

    /** The stored hash (never the password itself), for the persistence layer. */
    public String getPasswordHash() {
        return passwordHash;
    }

    @Override
    public int getId() {
        return userId;
    }

    @Override
    public void setId(int id) {
        this.userId = id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getGmailAddress() {
        return gmailAddress;
    }

    public void setGmailAddress(String gmailAddress) {
        this.gmailAddress = gmailAddress == null ? "" : gmailAddress.trim();
    }
}
