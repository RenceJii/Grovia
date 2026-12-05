package com.javarice.gwds.ui.forms;

import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormPanel;
import java.util.Arrays;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Create / edit form for supplier profiles.
 */
public class SupplierForm extends FormPanel {

    private final JTextField company;
    private final JTextField permitTin;
    private final JComboBox<String> category;
    private final JTextArea products;
    private final JTextField serviceArea;
    private final JTextField phone;
    private final JTextField altPhone;
    private final JTextField contact;
    private final JTextField email;
    private final JTextField gmail;
    private final JTextField address;
    private final JTextField warehouse;
    private final JCheckBox verified;
    private final String logo;

    public SupplierForm(Supplier existing) {
        super(2);
        boolean edit = existing != null;
        logo = edit ? existing.getLogo() : "";
        addSection("Company");
        company = addField("Company Name", Fields.text(edit ? existing.getCompanyName() : ""), true, 1, null);
        permitTin = addField("Business Permit / TIN", Fields.text(edit ? existing.getBusinessPermitTin() : ""), false, 1, "Optional for admin entry");
        category = addField("Category", Fields.combo(Arrays.asList(Supplier.CATEGORIES)), true);
        category.setSelectedItem(edit ? existing.getCategory() : Supplier.CATEGORIES[0]);
        serviceArea = addField("Service Area", Fields.text(edit ? existing.getServiceArea() : ""), true, 1,
                "Cities or areas they deliver to");
        products = Fields.area(edit ? existing.getProductsOffered() : "", 2);
        addField("Products Offered", Fields.scroll(products), true, 2, null);
        addSection("Contact");
        phone = addField("Contact Number", Fields.text(edit ? existing.getContactNumber() : ""), true, 1,
                "09XXXXXXXXX, +639XXXXXXXXX, 032XXXXXXX or +6332XXXXXXX");
        altPhone = addField("Alternate Number", Fields.text(edit ? existing.getAlternateNumber() : ""), false, 1, "Optional");
        contact = addField("Contact Person", Fields.text(edit ? existing.getFullName() : ""), false, 1, "Optional");
        email = addField("E-mail Address", Fields.text(edit ? existing.getEmail() : ""), false, 1, "Optional");
        gmail = addField("Linked Gmail (Optional)", Fields.text(edit ? existing.getGmailAddress() : ""), false, 1, "Optional @gmail.com");
        address = addField("Business Address", Fields.text(edit ? existing.getAddress() : ""), false, 1, null);
        warehouse = addField("Warehouse Address", Fields.text(edit ? existing.getWarehouseAddress() : ""), false, 2, "Optional");
        addSection("Verification");
        verified = new JCheckBox("Supplier documents have been verified by an administrator");
        verified.setOpaque(false);
        verified.setSelected(edit && existing.isVerified());
        addField("Verified Supplier", verified, false, 2, "Only products of verified suppliers can be ordered by customers.");
    }

    public Supplier toDraft() {
        Supplier s = new Supplier();
        s.setCompanyName(Fields.value(company));
        s.setBusinessPermitTin(Fields.value(permitTin));
        s.setCategory((String) category.getSelectedItem());
        s.setProductsOffered(products.getText().trim());
        s.setServiceArea(Fields.value(serviceArea));
        s.setContactNumber(Fields.value(phone));
        s.setAlternateNumber(Fields.value(altPhone));
        s.setFullName(Fields.value(contact));
        s.setEmail(Fields.value(email));
        s.setGmailAddress(Fields.value(gmail));
        s.setAddress(Fields.value(address));
        s.setWarehouseAddress(Fields.value(warehouse));
        s.setLogo(logo);
        s.setVerified(verified.isSelected());
        return s;
    }
}
