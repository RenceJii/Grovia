package com.javarice.gwds.ui.forms;

import com.javarice.gwds.model.ServiceArea;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormPanel;
import com.javarice.gwds.util.Format;
import java.util.Arrays;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JTextField;

/**
 * Create / edit form for Cebu City service areas (barangays).
 */
public class ServiceAreaForm extends FormPanel {

    private final JTextField barangay;
    private final JComboBox<String> district;
    private final JTextField distance;
    private final JCheckBox active;

    public ServiceAreaForm(ServiceArea existing, double maxDistanceKm) {
        super(2);
        boolean edit = existing != null;
        barangay = addField("Barangay Name", Fields.text(edit ? existing.getBarangay() : ""), true, 2, null);
        district = addField("District", Fields.combo(Arrays.asList(ServiceArea.DISTRICTS)), true);
        district.setSelectedItem(edit ? existing.getDistrict() : ServiceArea.DISTRICTS[0]);
        distance = addField("Distance from Hub (km)", Fields.text(edit ? Format.number(existing.getDistanceKm()) : ""), true, 1,
                "Current delivery limit: " + Format.km(maxDistanceKm));
        active = new JCheckBox("Accept deliveries to this barangay");
        active.setOpaque(false);
        active.setSelected(!edit || existing.isActive());
        addField("Active", active, false, 2, null);
    }

    public ServiceArea toDraft() throws ValidationException {
        ServiceArea a = new ServiceArea();
        a.setBarangay(Fields.value(barangay));
        a.setDistrict((String) district.getSelectedItem());
        a.setDistanceKm(Fields.parseDouble(distance, "Distance from hub (km)"));
        a.setActive(active.isSelected());
        return a;
    }
}
