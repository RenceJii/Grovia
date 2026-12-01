package com.javarice.gwds.ui.forms;

import com.javarice.gwds.model.Rider;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormPanel;
import javax.swing.JCheckBox;
import javax.swing.JTextField;

/**
 * Create / edit form for delivery riders (administrator).
 */
public class RiderForm extends FormPanel {

    private final JTextField name;
    private final JTextField email;
    private final JTextField phone;
    private final JTextField vehicle;
    private final JCheckBox active;

    public RiderForm(Rider existing) {
        super(2);
        boolean edit = existing != null;
        name = addField("Full Name", Fields.text(edit ? existing.getFullName() : ""), true, 2, null);
        email = addField("E-mail Address", Fields.text(edit ? existing.getEmail() : ""), true);
        phone = addField("Contact Number", Fields.text(edit ? existing.getContactNumber() : ""), true, 1,
                "09XXXXXXXXX or a Cebu landline");
        vehicle = addField("Vehicle", Fields.text(edit ? existing.getVehicle() : ""), true, 2,
                "Type and plate, for example Motorcycle XRM-1188");
        active = new JCheckBox("Can be assigned new deliveries");
        active.setOpaque(false);
        active.setSelected(!edit || existing.isActive());
        addField("Active", active, false, 2, null);
    }

    public Rider toDraft() {
        Rider r = new Rider();
        r.setFullName(Fields.value(name));
        r.setEmail(Fields.value(email));
        r.setContactNumber(Fields.value(phone));
        r.setVehicle(Fields.value(vehicle));
        r.setActive(active.isSelected());
        return r;
    }
}
