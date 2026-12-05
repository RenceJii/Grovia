package com.javarice.gwds.ui.forms;

import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.MembershipStatus;
import com.javarice.gwds.model.MembershipTier;
import com.javarice.gwds.model.ServiceArea;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormPanel;
import java.util.Arrays;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Create / edit form for customer accounts and membership applications.
 */
public class CustomerForm extends FormPanel {

    private final JTextField name;
    private final JTextField email;
    private final JTextField gmail;
    private final JTextField phone;
    private final JTextField business;
    private final JComboBox<ServiceArea> barangay;
    private final JTextField address;
    private final JComboBox<MembershipStatus> membership;
    private final JComboBox<MembershipTier> tier;
    private final JTextArea documents;

    public CustomerForm(Services services, Customer existing) {
        super(2);
        boolean edit = existing != null;
        addSection("Account details");
        name = addField("Full Name", Fields.text(edit ? existing.getFullName() : ""), true);
        email = addField("E-mail Address", Fields.text(edit ? existing.getEmail() : ""), true);
        gmail = addField("Linked Gmail (Optional)", Fields.text(edit ? existing.getGmailAddress() : ""), false, 1,
                "Optional @gmail.com address");
        phone = addField("Contact Number", Fields.text(edit ? existing.getContactNumber() : ""), true, 1,
                "09XXXXXXXXX, +639XXXXXXXXX or 032XXXXXXX");
        business = addField("Business Name", Fields.text(edit ? existing.getBusinessName() : ""), false, 2,
                "Optional (store, carinderia, restaurant)");

        addSection("Cebu City address");
        barangay = addField("Barangay", Fields.combo(services.areas.findAll()), true);
        barangay.setSelectedItem(edit ? existing.getBarangay() : null);
        if (!edit) {
            barangay.setSelectedIndex(-1);
        }
        address = addField("Street Address", Fields.text(edit ? existing.getDeliveryAddress() : ""), true);

        addSection("Membership");
        List<MembershipStatus> statuses = edit
                ? Arrays.asList(MembershipStatus.values())
                : Arrays.asList(MembershipStatus.NONE, MembershipStatus.PENDING);
        membership = addField("Membership Status", Fields.combo(statuses), true, 1,
                edit ? "Administrators may change the status directly."
                        : "Choose \"Pending Verification\" to apply for membership; an administrator reviews it.");
        membership.setSelectedItem(edit ? existing.getMembershipStatus() : MembershipStatus.NONE);
        tier = addField("Membership Tier", Fields.combo(Arrays.asList(MembershipTier.values())), true, 1, null);
        tier.setSelectedItem(edit ? existing.getMembershipTier() : MembershipTier.STANDARD);
        documents = Fields.area(edit ? existing.getMembershipDocuments() : "", 3);
        addField("Supporting Documents", Fields.scroll(documents), false, 2,
                "Required for membership, e.g. barangay clearance, DTI permit, proof of retail operation.");
    }

    public Customer toDraft() {
        Customer c = new Customer();
        c.setFullName(Fields.value(name));
        c.setEmail(Fields.value(email));
        c.setGmailAddress(Fields.value(gmail));
        c.setContactNumber(Fields.value(phone));
        c.setBusinessName(Fields.value(business));
        c.setBarangay((ServiceArea) barangay.getSelectedItem());
        c.setDeliveryAddress(Fields.value(address));
        c.setMembershipStatus((MembershipStatus) membership.getSelectedItem());
        c.setMembershipTier((MembershipTier) tier.getSelectedItem());
        c.setMembershipDocuments(documents.getText().trim());
        return c;
    }
}
