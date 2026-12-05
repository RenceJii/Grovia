package com.javarice.gwds.ui.forms;

import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.RiderStatus;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormPanel;
import java.util.Arrays;
import javax.swing.JComboBox;
import javax.swing.JTextField;

/**
 * Create / edit form for delivery riders.
 */
public class RiderForm extends FormPanel {

    private final JTextField name;
    private final JTextField email;
    private final JTextField gmail;
    private final JTextField phone;
    private final JComboBox<String> vehicleType;
    private final JTextField plateNumber;
    private final JComboBox<RiderStatus> status;

    public RiderForm(Rider existing) {
        super(2);
        boolean edit = existing != null;
        name = addField("Full Name", Fields.text(edit ? existing.getFullName() : ""), true, 2, null);
        email = addField("E-mail Address", Fields.text(edit ? existing.getEmail() : ""), true);
        gmail = addField("Linked Gmail (Optional)", Fields.text(edit ? existing.getGmailAddress() : ""), false, 1,
                "Optional @gmail.com address");
        phone = addField("Contact Number", Fields.text(edit ? existing.getContactNumber() : ""), true, 1,
                "09XXXXXXXXX or a Cebu landline");
        vehicleType = addField("Vehicle Type", Fields.combo(Arrays.asList("Motorcycle", "Van", "Truck", "Tricycle")), true);
        vehicleType.setEditable(true);
        vehicleType.setSelectedItem(edit && !existing.getVehicleType().isBlank() ? existing.getVehicleType() : "Motorcycle");
        plateNumber = addField("Plate Number", Fields.text(edit ? existing.getPlateNumber() : ""), true, 1,
                "For example XRM-1188");
        status = addField("Availability Status", Fields.combo(Arrays.asList(RiderStatus.values())), true, 1, null);
        status.setSelectedItem(edit ? existing.getStatus() : RiderStatus.ACTIVE);
    }

    public Rider toDraft() {
        Rider r = new Rider();
        r.setFullName(Fields.value(name));
        r.setEmail(Fields.value(email));
        r.setGmailAddress(Fields.value(gmail));
        r.setContactNumber(Fields.value(phone));
        Object vt = vehicleType.getEditor().getItem();
        r.setVehicleType(vt == null ? "" : vt.toString().trim());
        r.setPlateNumber(Fields.value(plateNumber));
        r.setStatus((RiderStatus) status.getSelectedItem());
        return r;
    }
}
