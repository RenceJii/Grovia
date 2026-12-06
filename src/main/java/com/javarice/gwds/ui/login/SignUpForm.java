package com.javarice.gwds.ui.login;

import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.MembershipTier;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.ServiceArea;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.ModernPasswordField;
import com.javarice.gwds.ui.components.ModernTextField;
import com.javarice.gwds.ui.components.PrimaryButton;
import com.javarice.gwds.ui.components.WrapText;
import com.javarice.gwds.ui.theme.Theme;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.util.Arrays;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;

/**
 * Role-specific registration form on the right side of the login window.
 * Supports Client, Supplier, and Rider accounts with optional Gmail linking.
 */
public class SignUpForm extends JPanel implements Theme.Themed {

    public static final String ROLE_CLIENT = "Client";
    public static final String ROLE_SUPPLIER = "Supplier";
    public static final String ROLE_RIDER = "Rider";

    private static final int MAX_WIDTH = 380;
    private final java.util.List<JLabel> fieldLabels = new java.util.ArrayList<>();

    private final JComboBox<String> role = Fields.combo(Arrays.asList(ROLE_CLIENT, ROLE_SUPPLIER, ROLE_RIDER));
    private final ModernTextField fullName = new ModernTextField("");
    private final ModernTextField username = new ModernTextField("");
    private final ModernPasswordField password = new ModernPasswordField();
    private final ModernTextField email = new ModernTextField("");
    private final ModernTextField phone = new ModernTextField("");
    private final ModernTextField gmail = new ModernTextField("");

    // Client-specific
    private final ModernTextField storeName = new ModernTextField("");
    private final JComboBox<ServiceArea> barangay;
    private final ModernTextField deliveryAddress = new ModernTextField("");
    private final JComboBox<MembershipTier> membershipTier = Fields.combo(Arrays.asList(MembershipTier.values()));
    private final JTextArea membershipDocs = Fields.area("", 2);

    // Supplier-specific
    private final ModernTextField companyName = new ModernTextField("");
    private final ModernTextField businessPermitTin = new ModernTextField("");
    private final ModernTextField warehouseAddress = new ModernTextField("");
    private final JComboBox<String> supplierCategory = Fields.combo(Arrays.asList(Supplier.CATEGORIES));
    private final ModernTextField productsOffered = new ModernTextField("");
    private final ModernTextField serviceArea = new ModernTextField("Cebu City");

    // Rider-specific
    private final JComboBox<String> vehicleType = Fields.combo(Arrays.asList("Motorcycle", "Van", "Truck", "Tricycle"));
    private final ModernTextField plateNumber = new ModernTextField("");

    private final CardLayout roleCards = new CardLayout();
    private final JPanel rolePanel = new JPanel(roleCards);
    private final WrapText error = new WrapText("", Theme.font(Font.BOLD, 12), Theme.dangerText());
    private final PrimaryButton submit = new PrimaryButton("Create Account");
    private final AppButton backToSignIn = new AppButton("Back to sign in", AppButton.Variant.SECONDARY);
    private final JScrollPane scroll;

    public SignUpForm(Services services) {
        super(new BorderLayout());
        setOpaque(false);

        this.barangay = Fields.combo(services.areas.findAll());
        if (this.barangay.getItemCount() > 0) {
            this.barangay.setSelectedIndex(0);
        }

        role.setName("signup.role");
        fullName.setName("signup.fullName");
        fullName.setPlaceholder("Full name or contact person");
        username.setName("signup.username");
        username.setPlaceholder("Choose a username (min 3 chars)");
        password.setName("signup.password");
        password.setPlaceholder("Choose a password (min 6 chars)");
        email.setName("signup.email");
        email.setPlaceholder("name@business.com");
        phone.setName("signup.phone");
        phone.setPlaceholder("09XXXXXXXXX or 032XXXXXXX");
        gmail.setName("signup.gmail");
        gmail.setPlaceholder("Optional: link @gmail.com account");

        storeName.setName("signup.client.storeName");
        storeName.setPlaceholder("Sari-sari store, carinderia, or mini mart");
        barangay.setName("signup.client.barangay");
        deliveryAddress.setName("signup.client.address");
        deliveryAddress.setPlaceholder("Street / building address");
        membershipTier.setName("signup.client.tier");
        membershipDocs.setName("signup.client.docs");

        companyName.setName("signup.supplier.company");
        companyName.setPlaceholder("Registered company name");
        businessPermitTin.setName("signup.supplier.permit");
        businessPermitTin.setPlaceholder("Business Permit No. or TIN");
        warehouseAddress.setName("signup.supplier.warehouse");
        warehouseAddress.setPlaceholder("Warehouse street & city");
        supplierCategory.setName("signup.supplier.category");
        productsOffered.setName("signup.supplier.products");
        productsOffered.setPlaceholder("e.g. Rice, cooking oil, condiments");
        serviceArea.setName("signup.supplier.serviceArea");

        vehicleType.setEditable(true);
        vehicleType.setName("signup.rider.vehicleType");
        plateNumber.setName("signup.rider.plateNumber");
        plateNumber.setPlaceholder("e.g. XRM-1188");

        JPanel clientFields = verticalPanel();
        addTo(clientFields, field("Store Name *", storeName), 0);
        addTo(clientFields, field("Barangay *", barangay), 10);
        addTo(clientFields, field("Delivery Address *", deliveryAddress), 10);
        addTo(clientFields, field("Membership Tier *", membershipTier), 10);
        addTo(clientFields, labeledComponent("Membership Documents (optional)", Fields.scroll(membershipDocs), 60), 10);

        JPanel supplierFields = verticalPanel();
        addTo(supplierFields, field("Company Name *", companyName), 0);
        addTo(supplierFields, field("Business Permit / TIN *", businessPermitTin), 10);
        addTo(supplierFields, field("Warehouse Address *", warehouseAddress), 10);
        addTo(supplierFields, field("Primary Category *", supplierCategory), 10);
        addTo(supplierFields, field("Products Offered", productsOffered), 10);
        addTo(supplierFields, field("Service Area", serviceArea), 10);

        JPanel riderFields = verticalPanel();
        addTo(riderFields, field("Vehicle Type *", vehicleType), 0);
        addTo(riderFields, field("Plate Number *", plateNumber), 10);

        rolePanel.setOpaque(false);
        rolePanel.add(clientFields, ROLE_CLIENT);
        rolePanel.add(supplierFields, ROLE_SUPPLIER);
        rolePanel.add(riderFields, ROLE_RIDER);
        role.addActionListener(e -> {
            roleCards.show(rolePanel, selectedRole());
            clearError();
            revalidate();
            repaint();
        });

        JPanel col = verticalPanel();
        col.setBorder(new EmptyBorder(24, 24, 24, 24));
        JLabel heading = new JLabel("Create Grovia Account");
        heading.setFont(Theme.font(Font.BOLD, 24));
        heading.setForeground(Theme.text());
        JLabel sub = new JLabel("Sign up as a Client, Supplier, or Rider.");
        sub.setFont(Theme.font(Font.PLAIN, 13));
        sub.setForeground(Theme.muted());
        addTo(col, heading, 0);
        addTo(col, sub, 2);
        addTo(col, field("Account Role *", role), 14);
        addTo(col, field("Full Name *", fullName), 10);
        addTo(col, field("Username *", username), 10);
        addTo(col, field("Password *", password), 10);
        addTo(col, field("Email *", email), 10);
        addTo(col, field("Contact Number *", phone), 10);
        addTo(col, field("Link Gmail Account (Optional)", gmail), 10);
        addTo(col, rolePanel, 12);

        error.setName("signup.error");
        error.setVisible(false);
        addTo(col, error, 10);

        submit.setName("signup.submit");
        submit.setFont(Theme.font(Font.BOLD, 14));
        addTo(col, stretch(submit, 44), 14);

        backToSignIn.setName("signup.back");
        addTo(col, stretch(backToSignIn, 40), 10);

        JPanel centerWrap = new JPanel(new GridBagLayout());
        centerWrap.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.anchor = GridBagConstraints.NORTH;
        gbc.weightx = 1;
        gbc.weighty = 1;
        centerWrap.add(col, gbc);

        scroll = new JScrollPane(centerWrap);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        add(scroll, BorderLayout.CENTER);
        refreshTheme();
    }

    @Override
    public final void refreshTheme() {
        error.setForeground(Theme.dangerText());
        Color lblColor = Theme.isDark() ? com.javarice.gwds.ui.theme.ThemePalette.ON_DARK_MUTED
                : com.javarice.gwds.ui.theme.ThemePalette.SLATE_600;
        for (JLabel l : fieldLabels) {
            l.setForeground(lblColor);
        }
    }

    public void focusFirst() {
        fullName.requestFocusInWindow();
    }

    private static JPanel verticalPanel() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        return p;
    }

    private static void addTo(JPanel col, JComponent c, int gapAbove) {
        if (gapAbove > 0) {
            col.add(Box.createVerticalStrut(gapAbove));
        }
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        col.add(c);
    }

    private JComponent field(String text, JComponent input) {
        return labeledComponent(text, input, 38);
    }

    private JComponent labeledComponent(String text, JComponent input, int height) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setOpaque(false);
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(Font.BOLD, 12));
        l.setForeground(Theme.isDark() ? com.javarice.gwds.ui.theme.ThemePalette.ON_DARK_MUTED
                : com.javarice.gwds.ui.theme.ThemePalette.SLATE_600);
        l.setLabelFor(input);
        fieldLabels.add(l);
        p.add(l, BorderLayout.NORTH);
        p.add(stretch(input, height), BorderLayout.CENTER);
        p.setMaximumSize(new Dimension(MAX_WIDTH, p.getPreferredSize().height));
        return p;
    }

    private static JComponent stretch(JComponent c, int h) {
        c.setPreferredSize(new Dimension(MAX_WIDTH, h));
        c.setMaximumSize(new Dimension(MAX_WIDTH, h));
        return c;
    }

    public String selectedRole() {
        return (String) role.getSelectedItem();
    }

    public String username() {
        return username.getText().trim();
    }

    public String password() {
        return new String(password.getPassword());
    }

    public Customer toClientDraft() {
        Customer c = new Customer();
        c.setFullName(fullName.getText().trim());
        c.setEmail(email.getText().trim());
        c.setGmailAddress(gmail.getText().trim());
        c.setContactNumber(phone.getText().trim());
        c.setStoreName(storeName.getText().trim());
        c.setBarangay((ServiceArea) barangay.getSelectedItem());
        c.setDeliveryAddress(deliveryAddress.getText().trim());
        c.setMembershipTier((MembershipTier) membershipTier.getSelectedItem());
        c.setMembershipDocuments(membershipDocs.getText().trim());
        return c;
    }

    public Supplier toSupplierDraft() {
        Supplier s = new Supplier();
        s.setFullName(fullName.getText().trim());
        s.setEmail(email.getText().trim());
        s.setGmailAddress(gmail.getText().trim());
        s.setContactNumber(phone.getText().trim());
        s.setCompanyName(companyName.getText().trim());
        s.setBusinessPermitTin(businessPermitTin.getText().trim());
        s.setWarehouseAddress(warehouseAddress.getText().trim());
        s.setAddress(warehouseAddress.getText().trim());
        s.setCategory((String) supplierCategory.getSelectedItem());
        s.setProductsOffered(productsOffered.getText().trim());
        s.setServiceArea(serviceArea.getText().trim());
        return s;
    }

    public Rider toRiderDraft() {
        Rider r = new Rider();
        r.setFullName(fullName.getText().trim());
        r.setEmail(email.getText().trim());
        r.setGmailAddress(gmail.getText().trim());
        r.setContactNumber(phone.getText().trim());
        Object vt = vehicleType.getEditor().getItem();
        r.setVehicleType(vt == null ? "" : vt.toString().trim());
        r.setPlateNumber(plateNumber.getText().trim());
        return r;
    }

    public PrimaryButton submitButton() {
        return submit;
    }

    public AppButton backButton() {
        return backToSignIn;
    }

    public void showError(String message) {
        error.setText(message);
        error.setVisible(true);
        error.getAccessibleContext().setAccessibleName("Error: " + message);
        revalidate();
        repaint();
        javax.swing.SwingUtilities.invokeLater(() -> error.scrollRectToVisible(new java.awt.Rectangle(0, 0, 10, 40)));
    }

    public void clearError() {
        error.setVisible(false);
        error.setText("");
    }
}
