package com.javarice.gwds.ui;

import com.javarice.gwds.model.User;
import com.javarice.gwds.model.Delivery;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderItem;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.model.Product;
import com.javarice.gwds.service.AuthService;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.Brand;
import com.javarice.gwds.ui.components.FullScreen;
import com.javarice.gwds.ui.login.ShowcaseData;
import com.javarice.gwds.ui.login.ShowcasePanel;
import com.javarice.gwds.ui.login.SignInForm;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Toolkit;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javax.swing.JFrame;
import javax.swing.JPanel;

/**
 * Sign-in window and its controller: a 55 / 45 split of {@link ShowcasePanel} (live metrics on
 * Deep Slate Navy) and {@link SignInForm} (credentials on white). Signing in goes through
 * {@link AuthService}; the demo account is admin / admin123.
 */
public class LoginFrame extends JFrame {

    private final Services services;
    private final Consumer<User> onSignedIn;
    private final SignInForm form = new SignInForm(new String[][]{
        {"Admin", AuthService.DEMO_USERNAME, AuthService.DEMO_PASSWORD},
        {"Client", AuthService.DEMO_CLIENT, AuthService.DEMO_CLIENT_PASSWORD},
        {"Supplier", AuthService.DEMO_SUPPLIER, AuthService.DEMO_SUPPLIER_PASSWORD},
        {"Rider", AuthService.DEMO_RIDER, AuthService.DEMO_RIDER_PASSWORD}});

    public LoginFrame(Services services, Consumer<User> onSignedIn) {
        super("Sign in to Grovia");
        this.services = services;
        this.onSignedIn = onSignedIn;
        form.setFootnote(services.savesToDatabase()
                ? "Records are saved in the MySQL database."
                : "Demo mode: sample data in memory. Changes are lost when Grovia closes.");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setIconImages(Brand.windowIcons());
        setMinimumSize(new Dimension(1040, 700));
        setSize(1200, 760);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        c.gridx = 0;
        c.weightx = 0.55;
        root.add(new ShowcasePanel(showcaseData()), c);
        c.gridx = 1;
        c.weightx = 0.45;
        root.add(form, c);
        // equal preferred widths so GridBagLayout splits purely by weight (55 / 45)
        for (java.awt.Component part : root.getComponents()) {
            part.setPreferredSize(new Dimension(10, 10));
        }
        setContentPane(root);

        form.submitButton().addActionListener(e -> attempt());
        getRootPane().setDefaultButton(form.submitButton());
        FullScreen.install(this);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                form.focusFirst();
            }
        });
    }

    private void attempt() {
        try {
            User user = services.auth.signIn(form.username(), form.password());
            form.clearError();
            dispose();
            onSignedIn.accept(user);
        } catch (ValidationException ex) {
            form.showError(ex.getMessage(), AuthService.USERNAME.equals(ex.getField()));
            Toolkit.getDefaultToolkit().beep();
        }
    }

    /** Text shown in the error line after a failed sign-in (used by the automated UI test). */
    public String getErrorText() {
        return form.errorText();
    }

    /** Live metrics from the in-memory data; the built-in sample when there is none. */
    private ShowcaseData showcaseData() {
        List<Product> products = services.products.findAll();
        if (products.isEmpty()) {
            return ShowcaseData.sample();
        }
        int active = (int) products.stream().filter(p -> p.getStockQuantity() > 0).count();

        String code = "No dispatch yet";
        String place = "Deliveries appear here";
        String status = "Pending";
        // the latest completed drop, or the latest delivery of any status if none is delivered yet
        List<Delivery> deliveries = services.deliveries.findAll();
        Delivery latest = deliveries.stream().filter(d -> d.getStatus() == DeliveryStatus.DELIVERED)
                .max(Comparator.comparing(Delivery::getLastUpdated))
                .orElse(deliveries.stream().max(Comparator.comparing(Delivery::getLastUpdated)).orElse(null));
        if (latest != null && latest.getOrder() != null) {
            code = latest.getOrder().getCode();
            place = latest.getBarangay();
            status = latest.getStatus().toString();
        }

        int[] units = new int[7];
        String[] days = new String[7];
        List<Order> orders = services.orders.findAll();
        for (int i = 0; i < 7; i++) {
            LocalDate day = LocalDate.now().minusDays(6 - i);
            days[i] = day.getDayOfWeek().getDisplayName(TextStyle.NARROW, Locale.ENGLISH);
            for (Order o : orders) {
                if (o.getStatus() != OrderStatus.CANCELLED && o.getOrderDate().toLocalDate().equals(day)) {
                    for (OrderItem it : o.getItems()) {
                        units[i] += it.getQuantity();
                    }
                }
            }
        }
        return new ShowcaseData(code, place, status, active, products.size(), units, days);
    }
}
