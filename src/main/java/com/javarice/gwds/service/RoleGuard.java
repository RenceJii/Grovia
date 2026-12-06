package com.javarice.gwds.service;

import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.User;
import java.util.function.BooleanSupplier;

/**
 * Shared service-layer RBAC guard. Enforces positive role allowlists and actor ownership
 * against the signed-in session user so neither a UI bypass nor a parameter spoof can invoke
 * another role's or another account's mutations.
 */
final class RoleGuard {

    private java.util.function.Supplier<User> currentUser = () -> null;
    private BooleanSupplier strictSession = () -> false;

    void configure(java.util.function.Supplier<User> currentUser, BooleanSupplier strictSession) {
        this.currentUser = currentUser == null ? () -> null : currentUser;
        this.strictSession = strictSession == null ? () -> false : strictSession;
    }

    User current() {
        return currentUser.get();
    }

    boolean isStrictSession() {
        return strictSession.getAsBoolean();
    }

    /** Requires an Administrator when a session is active (or whenever strict session mode is enabled). */
    void requireAdmin(String deniedMessage) throws ValidationException {
        User u = current();
        if (u == null) {
            Validators.require(!isStrictSession(), "Sign in as an administrator to perform this action.");
            return;
        }
        Validators.require(u instanceof Administrator, deniedMessage);
    }

    /** Requires a Supplier (and matching ownership when {@code owner} is non-null). */
    void requireSupplier(Supplier owner, String roleMessage, String ownerMessage) throws ValidationException {
        User u = current();
        if (u == null) {
            Validators.require(!isStrictSession(), "Sign in as a supplier to perform this action.");
            return;
        }
        Validators.require(u instanceof Supplier, roleMessage);
        if (owner != null) {
            Validators.require(u.getId() == owner.getId(), ownerMessage);
        }
    }

    /** Requires a Customer (and matching ownership when {@code client} is non-null). */
    void requireCustomer(Customer client, String roleMessage, String ownerMessage) throws ValidationException {
        User u = current();
        if (u == null) {
            Validators.require(!isStrictSession(), "Sign in as a client to perform this action.");
            return;
        }
        Validators.require(u instanceof Customer, roleMessage);
        if (client != null) {
            Validators.require(u.getId() == client.getId(), ownerMessage);
        }
    }

    /** Requires a Rider (and matching ownership when {@code rider} is non-null). */
    void requireRider(Rider rider, String roleMessage, String ownerMessage) throws ValidationException {
        User u = current();
        if (u == null) {
            Validators.require(!isStrictSession(), "Sign in as a rider to perform this action.");
            return;
        }
        Validators.require(u instanceof Rider, roleMessage);
        if (rider != null) {
            Validators.require(u.getId() == rider.getId(), ownerMessage);
        }
    }

    /** Ensures the signed-in user matches the claimed actor parameter (prevents impersonation). */
    void requireSelf(User claimedActor, String deniedMessage) throws ValidationException {
        User u = current();
        if (u == null) {
            Validators.require(!isStrictSession(), "Sign in to perform this action.");
            return;
        }
        Validators.require(claimedActor != null && u.getId() == claimedActor.getId(), deniedMessage);
    }
}
