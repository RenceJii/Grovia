package com.javarice.gwds.controller;

import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.AppButton;
import java.awt.Window;
import java.util.function.Predicate;

/**
 * Module-specific action on the selected record (e.g. "Approve Membership").
 */
public final class ExtraAction<T> {

    /** Performs the action; returns the success message, or null if the user cancelled. */
    public interface Performer<T> {
        String perform(Window owner, T record) throws ValidationException;
    }

    private final String label;
    private final AppButton.Variant variant;
    private final Predicate<T> enabledFor;
    private final Performer<T> performer;

    public ExtraAction(String label, AppButton.Variant variant, Predicate<T> enabledFor, Performer<T> performer) {
        this.label = label;
        this.variant = variant;
        this.enabledFor = enabledFor;
        this.performer = performer;
    }

    public String label() {
        return label;
    }

    public AppButton.Variant variant() {
        return variant;
    }

    public boolean isEnabledFor(T record) {
        return record != null && enabledFor.test(record);
    }

    public String perform(Window owner, T record) throws ValidationException {
        return performer.perform(owner, record);
    }
}
