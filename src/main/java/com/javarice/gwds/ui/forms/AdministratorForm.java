package com.javarice.gwds.ui.forms;

import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormPanel;
import java.util.Arrays;
import javax.swing.JComboBox;
import javax.swing.JTextField;

/**
 * Create / edit form for administrator accounts.
 */
public class AdministratorForm extends FormPanel {

    private final JTextField name;
    private final JTextField email;
    private final JComboBox<String> level;

    public AdministratorForm(Administrator existing) {
        super(1);
        boolean edit = existing != null;
        name = addField("Full Name", Fields.text(edit ? existing.getFullName() : ""), true);
        email = addField("E-mail Address", Fields.text(edit ? existing.getEmail() : ""), true);
        level = addField("Admin Level", Fields.combo(Arrays.asList(Administrator.LEVELS)), true, 1,
                "Super Admins manage accounts and pricing; Staff handle day-to-day records.");
        level.setSelectedItem(edit ? existing.getAdminLevel() : Administrator.STAFF);
    }

    public Administrator toDraft() {
        Administrator a = new Administrator();
        a.setFullName(Fields.value(name));
        a.setEmail(Fields.value(email));
        a.setAdminLevel((String) level.getSelectedItem());
        return a;
    }
}
