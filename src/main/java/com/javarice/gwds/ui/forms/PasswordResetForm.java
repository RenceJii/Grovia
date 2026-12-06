package com.javarice.gwds.ui.forms;

import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.FormPanel;
import com.javarice.gwds.ui.components.ModernPasswordField;

/**
 * Administrator: set a new temporary password for an account.
 */
public class PasswordResetForm extends FormPanel {

    private final ModernPasswordField password;
    private final ModernPasswordField confirm;

    public PasswordResetForm() {
        super(2);
        password = addField("New Password", new ModernPasswordField("Enter temporary password"), true, 2,
                "At least 6 characters; tell the user privately");
        confirm = addField("Confirm Password", new ModernPasswordField("Re-enter temporary password"), true, 2, null);
    }

    /** The new password, once both fields match. */
    public String password() throws ValidationException {
        String p = new String(password.getPassword());
        if (!p.equals(new String(confirm.getPassword()))) {
            throw new ValidationException("The two passwords do not match.", "Confirm Password");
        }
        return p;
    }
}
