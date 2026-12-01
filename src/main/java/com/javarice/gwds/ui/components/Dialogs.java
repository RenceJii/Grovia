package com.javarice.gwds.ui.components;

import java.awt.Component;
import javax.swing.JOptionPane;

/**
 * Standard confirmation and message dialogs.
 */
public final class Dialogs {

    private Dialogs() {
    }

    /** Destructive confirmation; "Cancel" is the default (safe) choice. */
    public static boolean confirm(Component parent, String title, String message, String confirmLabel) {
        Object[] options = {confirmLabel, "Cancel"};
        int r = JOptionPane.showOptionDialog(parent, Toast.html(message, 340), title,
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[1]);
        return r == 0;
    }

    public static void error(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, Toast.html(message, 340), title, JOptionPane.ERROR_MESSAGE);
    }

    public static void info(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, Toast.html(message, 340), title, JOptionPane.INFORMATION_MESSAGE);
    }
}
