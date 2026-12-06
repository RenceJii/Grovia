package com.javarice.gwds.controller;

import com.javarice.gwds.model.User;
import com.javarice.gwds.service.ChatService;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.forms.PasswordResetForm;
import com.javarice.gwds.ui.table.Column;
import java.awt.Window;
import java.util.List;

/**
 * Administrator: every account on the platform with its sign-in name. Passwords are stored only
 * as hashes, so they are never shown; an administrator can set a new temporary one instead.
 */
public class UserAccountsController extends ModuleController<User> {

    private static final List<String> ROLES = List.of("All roles", "Administrator", "Client", "Supplier", "Rider");

    private final java.util.function.Supplier<User> admin;

    public UserAccountsController(Services services, java.util.function.Supplier<User> admin) {
        super(services);
        this.admin = admin;
    }

    @Override
    public String title() {
        return "All Users";
    }

    @Override
    public String description() {
        return "Every account and its username. Passwords are stored encrypted and cannot be shown; use Reset Password to set a new one.";
    }

    @Override
    public String entityName() {
        return "User";
    }

    @Override
    public boolean canAdd() {
        return false;
    }

    @Override
    public boolean canEdit() {
        return false;
    }

    @Override
    public boolean canDelete() {
        return false;
    }

    @Override
    public List<Column<User>> columns() {
        return List.of(
                Column.of("ID", Column.Kind.ID, 60, User::getId),
                Column.text("Role", 110, ChatService::roleLabel),
                Column.text("Full Name", 180, User::getFullName),
                Column.text("Username", 140, u -> u.getUsername().isEmpty() ? "No login" : u.getUsername()),
                Column.text("E-mail", 210, User::getEmail),
                Column.text("Password", 110, u -> u.getUsername().isEmpty() ? "-" : "Encrypted"));
    }

    @Override
    public List<User> loadAll() {
        return services.auth.allAccounts();
    }

    @Override
    public int idOf(User u) {
        return u.getId();
    }

    @Override
    public String label(User u) {
        return u.getFullName();
    }

    @Override
    public String searchText(User u) {
        return lower(String.valueOf(u.getId()), ChatService.roleLabel(u), u.getFullName(), u.getUsername(),
                u.getEmail(), u.getGmailAddress());
    }

    @Override
    public List<String> filterOptions() {
        return ROLES;
    }

    @Override
    public boolean matchesFilter(User u, String option) {
        return ChatService.roleLabel(u).equals(option);
    }

    @Override
    public RecordDetails details(User u) {
        return new RecordDetails(u.getFullName(), ChatService.roleLabel(u) + " #" + u.getId(), null)
                .section("Sign-in")
                .field("Username", u.getUsername().isEmpty() ? "No login" : u.getUsername())
                .field("Password", u.getUsername().isEmpty() ? "-" : "Stored encrypted; use Reset Password to set a new one")
                .section("Contact")
                .field("E-mail", u.getEmail())
                .field("Linked Gmail", u.getGmailAddress().isEmpty() ? "-" : u.getGmailAddress())
                .field("Subtitle", ChatService.subtitle(u));
    }

    @Override
    public List<ExtraAction<User>> extraActions() {
        return List.of(new ExtraAction<>("Reset Password", AppButton.Variant.SECONDARY, u -> !u.getUsername().isEmpty(),
                (owner, u) -> {
                    PasswordResetForm form = new PasswordResetForm();
                    User saved = showForm(owner, "Reset Password", "Set a new temporary password for " + u.getFullName()
                            + " (" + u.getUsername() + ").", form, "Reset Password", () -> {
                                services.auth.resetPassword(admin.get(), u.getId(), form.password());
                                return u;
                            });
                    return saved == null ? null : u.getFullName() + " can now sign in as " + u.getUsername() + " with the new password.";
                }));
    }

    @Override
    public User create(Window owner) {
        return null;
    }

    @Override
    public User edit(Window owner, User u) {
        return null;
    }

    @Override
    protected void deleteRecord(User u) throws ValidationException {
        throw new ValidationException("Accounts are removed from their own pages.");
    }
}
