package com.javarice.gwds.controller;

import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.Dialogs;
import com.javarice.gwds.ui.components.FormDialog;
import com.javarice.gwds.ui.table.Column;
import java.awt.Window;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.JComponent;

/**
 * Coordinates one management module: it tells the generic CrudPanel what to show and
 * turns UI events (Add, Edit, Delete, extra actions) into service calls.
 */
public abstract class ModuleController<T> {

    /** A service call that produces the saved record. */
    protected interface Saver<T> {
        T save() throws ValidationException;
    }

    protected final Services services;

    /** True when records are saved to MySQL; false in demo mode. */
    public boolean savesToDatabase() {
        return services.savesToDatabase();
    }

    protected ModuleController(Services services) {
        this.services = services;
    }

    // ---------------------------------------------------------------- description

    public abstract String title();

    public abstract String description();

    public abstract String entityName();

    public String addLabel() {
        return "Add " + entityName();
    }

    // What the signed-in role may do on this page. The page hides what is not allowed; the
    // services still enforce the rules, so hiding a button is never the only protection.

    public boolean canAdd() {
        return true;
    }

    public boolean canEdit() {
        return true;
    }

    public boolean canDelete() {
        return true;
    }

    /** False hides the "Record details" side panel; View Details still opens the full dialog. */
    public boolean showsDetailsPanel() {
        return true;
    }

    public String searchPlaceholder() {
        return "Search " + title().toLowerCase() + "...";
    }

    public String emptyTitle() {
        return "No " + title().toLowerCase() + " yet";
    }

    public String emptyHint() {
        return "Click \"" + addLabel() + "\" to create the first record.";
    }

    // ---------------------------------------------------------------- READ

    public abstract List<Column<T>> columns();

    public abstract List<T> loadAll();

    public abstract int idOf(T record);

    public abstract String label(T record);

    /** Text the search box matches against (case-insensitive). */
    public abstract String searchText(T record);

    public List<String> filterOptions() {
        return Collections.emptyList();
    }

    public boolean matchesFilter(T record, String option) {
        return true;
    }

    public abstract RecordDetails details(T record);

    // ---------------------------------------------------------------- CREATE / UPDATE / DELETE

    /** Opens the create form; returns the new record, or null if cancelled. */
    public abstract T create(Window owner);

    /** Opens the edit form populated with the record; returns it, or null if cancelled. */
    public abstract T edit(Window owner, T record);

    protected abstract void deleteRecord(T record) throws ValidationException;

    /** Extra sentence shown in the delete confirmation. */
    protected String deleteWarning(T record) {
        return "";
    }

    /** Asks for confirmation, then deletes. Returns true only if the record was removed. */
    public boolean delete(Window owner, T record) {
        String warning = deleteWarning(record);
        String message = "Delete " + entityName().toLowerCase() + " \"" + label(record) + "\"?"
                + (warning.isEmpty() ? "" : "\n\n" + warning) + "\n\nThis action cannot be undone.";
        if (!Dialogs.confirm(owner, "Delete " + entityName(), message, "Delete")) {
            return false;
        }
        try {
            deleteRecord(record);
            return true;
        } catch (ValidationException e) {
            Dialogs.error(owner, "Cannot delete " + entityName().toLowerCase(), e.getMessage());
            return false;
        }
    }

    public List<ExtraAction<T>> extraActions() {
        return Collections.emptyList();
    }

    /** Shows a FormDialog and runs the saver when the user presses save. */
    protected T showForm(Window owner, String title, String subtitle, JComponent form, String saveLabel, Saver<T> saver) {
        final List<T> holder = new ArrayList<>(1);
        FormDialog dialog = new FormDialog(owner, title, subtitle, form, saveLabel);
        dialog.setAsync(savesToDatabase());
        dialog.setSaveAction(() -> {
            holder.clear();
            holder.add(saver.save());
        });
        return dialog.open() && !holder.isEmpty() ? holder.get(0) : null;
    }

    public boolean confirmDelete(Window owner, T record) {
        String warning = deleteWarning(record);
        String message = "Delete " + entityName().toLowerCase() + " \"" + label(record) + "\"?"
                + (warning.isEmpty() ? "" : "\n\n" + warning) + "\n\nThis action cannot be undone.";
        return Dialogs.confirm(owner, "Delete " + entityName(), message, "Delete");
    }

    public void performDelete(T record) throws ValidationException {
        deleteRecord(record);
    }

    protected static String lower(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p != null) {
                sb.append(p.toLowerCase()).append(' ');
            }
        }
        return sb.toString();
    }
}
