package com.javarice.gwds.verify;

import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.FulfillmentType;
import com.javarice.gwds.model.MembershipStatus;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.model.Product;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.MainFrame;
import com.javarice.gwds.ui.common.CrudPanel;
import com.javarice.gwds.ui.components.FormDialog;
import com.javarice.gwds.ui.components.Toast;
import com.javarice.gwds.ui.pages.PricingPanel;
import com.javarice.gwds.ui.theme.Theme;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JRootPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.text.JTextComponent;

/**
 * End-to-end UI verification: drives the real Swing windows (buttons, modal forms,
 * confirmation dialogs) for every C.R.U.D. module and checks that each JTable stays
 * synchronized with the in-memory collections. Needs a desktop session; windows appear
 * briefly while it runs. Run from NetBeans with "Run File".
 * Optional argument: folder for screenshots.
 */
public final class UiCrudVerification {

    interface Step {
        void handle(Window w) throws Exception;
    }

    private static int passed;
    private static final List<String> FAILURES = new ArrayList<>();
    private static MainFrame frame;
    private static Services sv;
    private static File shots;

    private UiCrudVerification() {
    }

    public static void main(String[] args) throws Exception {
        shots = new File(args.length > 0 ? args[0] : "ui-screenshots");
        shots.mkdirs();
        Thread watchdog = new Thread(() -> {
            try {
                Thread.sleep(300_000);
            } catch (InterruptedException e) {
                return;
            }
            System.out.println("TIMEOUT: UI verification did not finish");
            System.exit(3);
        });
        watchdog.setDaemon(true);
        watchdog.start();

        edt(() -> {
            Theme.setMode(Theme.Mode.LIGHT);
            Theme.install();
            sv = Services.withSampleData();
            frame = new MainFrame(sv);
            frame.setVisible(true);
            return null;
        });
        Thread.sleep(800);
        com.javarice.gwds.ui.SplashScreen splash = edt(() -> {
            com.javarice.gwds.ui.SplashScreen sp = new com.javarice.gwds.ui.SplashScreen();
            sp.start();
            return sp;
        });
        Thread.sleep(700);
        shot(splash.getRootPane(), "splash");
        edt(() -> {
            splash.dispose();
            return null;
        });
        // Sign-in shows the wrong-password error, then accepts the displayed demo credentials.
        boolean[] signedIn = {false};
        com.javarice.gwds.ui.LoginFrame login = edt(() -> {
            com.javarice.gwds.ui.LoginFrame lf = new com.javarice.gwds.ui.LoginFrame(Services.withSampleData(),
                    a -> signedIn[0] = true);
            lf.setVisible(true);
            return lf;
        });
        Thread.sleep(1400); // let the floating cards finish drifting in
        shot(login.getRootPane(), "login");
        edt(() -> {
            byName(login.getContentPane(), "login.themeToggle", AbstractButton.class).doClick();
            return null;
        });
        Thread.sleep(150);
        check(edt(() -> Theme.isDark()), "Theme: login toggle switches to Dark Mode");
        shot(login.getRootPane(), "login-dark");
        edt(() -> {
            byName(login.getContentPane(), "login.themeToggle", AbstractButton.class).doClick();
            return null;
        });
        check(edt(() -> !Theme.isDark()), "Theme: login toggle switches back to Light Mode");
        edt(() -> {
            byName(login.getContentPane(), "login.username", JTextField.class).setText("admin");
            byName(login.getContentPane(), "login.password", javax.swing.JPasswordField.class).setText("wrong");
            byName(login.getContentPane(), "login.submit", AbstractButton.class).doClick();
            return null;
        });
        check(edt(() -> login.getErrorText().contains("incorrect") && login.isShowing() && !signedIn[0]),
                "Sign-in: wrong password shows an inline error and stays on the login screen");
        shot(login.getRootPane(), "login-error");
        edt(() -> {
            byName(login.getContentPane(), "login.username", JTextField.class).setText("admin");
            byName(login.getContentPane(), "login.password", javax.swing.JPasswordField.class).setText("admin123");
            return null;
        });
        check(edt(() -> "Welcome back".equals(byName(login.getContentPane(), "login.heading", JLabel.class).getText())
                && "Sign in to your Grovia workspace".equals(byName(login.getContentPane(), "login.subtitle", JLabel.class).getText())),
                "Sign-in: displays Welcome back header and subtitle without demo clutter");
        edt(() -> {
            login.getRootPane().getDefaultButton().doClick();
            return null;
        });
        check(edt(() -> signedIn[0] && !login.isDisplayable()), "Sign-in: admin / admin123 opens the console (Enter key)");

        for (String page : new String[]{"dashboard", "products", "orders", "deliveries", "customers",
            "suppliers", "riders", "administrators", "areas", "pricing"}) {
            edt(() -> {
                frame.showPage(page);
                return null;
            });
            Thread.sleep(600); // let the page fade-in finish before the capture
            shot(frame.getRootPane(), "page-" + page);
        }

        check(edt(() -> {
            CrudPanel<?> ap = (CrudPanel<?>) frame.page("products");
            return ap != null && !ap.getAddButton().isVisible() && !ap.getEditButton().isVisible()
                    && !ap.getDeleteButton().isVisible()
                    && ap.getModel().getColumns().get(1).iconOf(ap.getModel().getRow(0)) != null
                    && frame.page("restocks") == null;
        }), "RBAC & Product photos: Admin console Products page is read-only with photos; Restocks stays supplier-only");
        run("Customers", UiCrudVerification::customers);
        run("Suppliers", UiCrudVerification::suppliers);
        run("Administrators", UiCrudVerification::administrators);
        run("Service Areas", UiCrudVerification::serviceAreas);
        run("Orders", UiCrudVerification::orders);
        run("Deliveries", UiCrudVerification::deliveries);
        run("User Reports", UiCrudVerification::userReports);
        run("All Users", UiCrudVerification::allUsers);
        run("Pricing & Discounts", UiCrudVerification::pricing);
        run("Empty states", UiCrudVerification::emptyStates);
        run("Full screen", UiCrudVerification::fullScreen);
        run("Product photos", UiCrudVerification::productPhotos);
        run("Role consoles", UiCrudVerification::roleConsoles);
        run("Option A UX & SaaS upgrades", UiCrudVerification::optionAUpgrades);

        System.out.println();
        System.out.println("UI C.R.U.D. VERIFICATION: " + passed + " passed, " + FAILURES.size() + " failed");
        for (String f : FAILURES) {
            System.out.println("  FAIL: " + f);
        }
        System.out.println("Screenshots: " + shots.getAbsolutePath());
        System.exit(FAILURES.isEmpty() ? 0 : 1);
    }

    // ================================================================== modules

    private static void products() throws Exception {
        CrudPanel<Product> p = panel("products");
        int before = rows(p);
        // invalid: blank form
        click(p.getAddButton(), w -> {
            press(w, "Add Product");
            expectError(w, "required", "blank product form rejected with inline error");
            FormDialog fd = (FormDialog) w;
            check("Product Name".equals(fd.getInvalidFieldName()), "Inline validation: the failing field (Product Name) is outlined");
            check(hasLabelContaining(w, "Product name is required"), "Inline validation: message shown under the field");
            check(fd.getRootPane().getDefaultButton() != null && "Add Product".equals(fd.getRootPane().getDefaultButton().getText()),
                    "Keyboard: Enter saves the Add / Edit dialog");
            shot(((JDialog) w).getRootPane(), "dialog-product-validation");
            setText(w, "Product Name", "x");
            check(fd.getInvalidFieldName() == null, "Inline validation: editing the field clears its error");
            press(w, "Cancel");
        });
        check(rows(p) == before, "rejected product not added to table");
        // invalid: wholesale >= retail
        click(p.getAddButton(), w -> {
            fillProduct(w, "UI Test Malagkit", "1500", "1600");
            press(w, "Add Product");
            expectError(w, "lower than the retail", "wholesale >= retail rejected");
            check("Wholesale Price (₱)".equals(((FormDialog) w).getInvalidFieldName()),
                    "Inline validation: the wholesale price field is outlined for a pricing rule");
            press(w, "Cancel");
        });
        // create
        click(p.getAddButton(), w -> {
            fillProduct(w, "UI Test Malagkit", "1500", "1400");
            press(w, "Add Product");
        });
        Product created = find(sv.products.findAll(), x -> x.getName().equals("UI Test Malagkit"));
        check(created != null, "CREATE: product saved to in-memory collection");
        check(rows(p) == before + 1 && tableHas(p, "UI Test Malagkit"), "CREATE: new product appears in the table");
        check(Toast.lastMessage().contains("created successfully"), "CREATE: success notification shown");
        synced(p, "after create");
        // read
        select(p, created);
        check(edt(() -> p.getEditButton().isEnabled() && p.getDeleteButton().isEnabled()), "READ: selecting a row enables actions");
        click(p.getViewButton(), w -> {
            check(hasLabel(w, "UI Test Malagkit") && hasLabel(w, "Wholesale price"), "READ: View Details dialog shows the record");
            shot(((JDialog) w).getRootPane(), "dialog-product-details");
            press(w, "Close");
        });
        // update
        select(p, created);
        click(p.getEditButton(), w -> {
            check("UI Test Malagkit".equals(text(w, "Product Name")), "UPDATE: edit form is pre-filled");
            setText(w, "Retail Price (₱)", "1550");
            setText(w, "Stock Quantity", "55");
            press(w, "Save Changes");
        });
        check(created.getRetailPrice() == 1550 && created.getStockQuantity() == 55, "UPDATE: changes saved to collection");
        check(Double.valueOf(1550.0).equals(tableValue(p, created, "Retail")), "UPDATE: table shows the new price");
        check(Toast.lastMessage().contains("updated successfully"), "UPDATE: success notification shown");
        // search & filter
        edt(() -> {
            p.getSearchField().setText("malagkit");
            return null;
        });
        check(edt(() -> p.getTable().getRowCount()) == 1, "READ: search filters the table");
        edt(() -> {
            p.getSearchField().setText("zzzz-no-such-product");
            return null;
        });
        check("nomatch".equals(edt(p::getVisibleCard)), "READ: no-match empty state shown for unmatched search");
        edt(() -> {
            p.getSearchField().setText("");
            p.getFilter().setSelectedItem("Low / out of stock");
            return null;
        });
        int low = (int) sv.products.findAll().stream().filter(Product::isLowStock).count();
        check(edt(() -> p.getTable().getRowCount()) == low, "READ: filter shows only low / out of stock products");
        edt(() -> {
            p.getFilter().setSelectedIndex(0);
            return null;
        });
        // empty selection
        edt(() -> {
            p.getTable().clearSelection();
            return null;
        });
        check(edt(() -> !p.getEditButton().isEnabled() && !p.getDeleteButton().isEnabled() && !p.getViewButton().isEnabled()),
                "Empty selection: View / Edit / Delete disabled");
        // delete blocked (product with orders)
        Product dinorado = find(sv.products.findAll(), x -> x.getName().equals("Dinorado Rice"));
        select(p, dinorado);
        click(p.getDeleteButton(), w -> press(w, "Delete"), w -> {
            check(hasLabelContaining(w, "cannot be deleted"), "DELETE: product with sales history is blocked with a message");
            press(w, "OK");
        });
        check(sv.products.findById(dinorado.getId()).isPresent(), "DELETE: blocked product still present");
        // delete: cancel then confirm
        select(p, created);
        click(p.getDeleteButton(), w -> press(w, "Cancel"));
        check(sv.products.findById(created.getId()).isPresent(), "DELETE: cancelling the confirmation keeps the record");
        select(p, created);
        click(p.getDeleteButton(), w -> {
            check(hasLabelContaining(w, "UI Test Malagkit"), "DELETE: confirmation dialog names the record");
            press(w, "Delete");
        });
        check(sv.products.findById(created.getId()).isEmpty(), "DELETE: removed from collection");
        check(rows(p) == before && !tableHas(p, "UI Test Malagkit"), "DELETE: removed from table");
        check(Toast.lastMessage().contains("deleted"), "DELETE: success notification shown");
        synced(p, "after delete");
    }

    private static void fillProduct(Window w, String name, String retail, String wholesale) {
        setText(w, "Product Name", name);
        setCombo(w, "Category", "Rice");
        setCombo(w, "Unit", "sack (25 kg)");
        selectCombo(w, "Supplier", o -> o.toString().startsWith("Atlas Milling"));
        setText(w, "Retail Price (₱)", retail);
        setText(w, "Wholesale Price (₱)", wholesale);
        setText(w, "Wholesale Minimum Qty", "10");
        setText(w, "Member Discount (%)", "2");
        setText(w, "Stock Quantity", "40");
        setText(w, "Reorder Level", "10");
    }

    private static void customers() throws Exception {
        CrudPanel<Customer> p = panel("customers");
        int before = rows(p);
        click(p.getAddButton(), w -> {
            fillCustomer(w, "UI Test Buyer", "not-an-email");
            press(w, "Register Customer");
            expectError(w, "not valid", "invalid e-mail rejected");
            setText(w, "E-mail Address", "ui.buyer@store.ph");
            selectCombo(w, "Membership Status", o -> o == MembershipStatus.PENDING);
            press(w, "Register Customer");
            expectError(w, "documents", "membership application without documents rejected");
            setText(w, "Supporting Documents", "DTI permit UI-001; barangay clearance");
            press(w, "Register Customer");
        });
        Customer c = find(sv.customers.findAll(), x -> x.getFullName().equals("UI Test Buyer"));
        check(c != null && c.getMembershipStatus() == MembershipStatus.PENDING, "CREATE: customer registered as Pending Verification");
        check(rows(p) == before + 1 && tableHas(p, "UI Test Buyer"), "CREATE: customer appears in table");
        synced(p, "after create");
        select(p, c);
        AbstractButton approve = extra(p, "Approve Membership");
        check(edt(approve::isEnabled), "Approve Membership enabled for pending application");
        click(approve, w -> press(w, "Approve"));
        check(c.isMember(), "UPDATE: administrator approved membership");
        check(tableValue(p, c, "Membership").equals("Member"), "UPDATE: table shows Member status");
        select(p, c);
        click(p.getEditButton(), w -> {
            check("ui.buyer@store.ph".equals(text(w, "E-mail Address")), "UPDATE: edit form pre-filled");
            setText(w, "Business Name", "UI Test Sari-Sari");
            press(w, "Save Changes");
        });
        check("UI Test Sari-Sari".equals(c.getBusinessName()) && tableHas(p, "UI Test Sari-Sari"), "UPDATE: change visible in table");
        select(p, c);
        click(p.getDeleteButton(), w -> press(w, "Delete"));
        check(sv.customers.findById(c.getId()).isEmpty() && rows(p) == before, "DELETE: customer removed from collection and table");
        synced(p, "after delete");
    }

    private static void fillCustomer(Window w, String name, String email) {
        setText(w, "Full Name", name);
        setText(w, "E-mail Address", email);
        setText(w, "Contact Number", "09175551234");
        selectCombo(w, "Barangay", o -> o.toString().startsWith("Banilad"));
        setText(w, "Street Address", "88 Banilad Road");
    }

    private static void suppliers() throws Exception {
        CrudPanel<com.javarice.gwds.model.Supplier> p = panel("suppliers");
        int before = rows(p);
        click(p.getAddButton(), w -> {
            press(w, "Add Supplier");
            expectError(w, "required", "blank supplier rejected");
            setText(w, "Company Name", "UI Test Traders");
            setText(w, "Business Address", "Mandaue Reclamation, Cebu City");
            setText(w, "Contact Person", "Test Person");
            setText(w, "Contact Number", "0322001122");
            setText(w, "E-mail Address", "ui@traders.ph");
            setText(w, "Products Offered", "Rice and corn grits");
            setText(w, "Service Area", "Cebu City");
            press(w, "Add Supplier");
        });
        com.javarice.gwds.model.Supplier s = find(sv.suppliers.findAll(), x -> x.getCompanyName().equals("UI Test Traders"));
        check(s != null && rows(p) == before + 1, "CREATE: supplier added to collection and table");
        select(p, s);
        click(extra(p, "Verify Supplier"));
        check(s.isVerified() && tableValue(p, s, "Status").equals("Verified"), "UPDATE: verification reflected in table");
        select(p, s);
        click(p.getEditButton(), w -> {
            setText(w, "Contact Person", "Updated Person");
            setText(w, "Service Area", "Cebu City, Talisay City");
            press(w, "Save Changes");
        });
        check("Updated Person".equals(s.getFullName()) && tableHas(p, "Cebu City, Talisay City"), "UPDATE: supplier edited and shown in table");
        select(p, s);
        click(p.getDeleteButton(), w -> press(w, "Delete"));
        check(sv.suppliers.findById(s.getId()).isEmpty() && rows(p) == before, "DELETE: supplier removed");
        synced(p, "after delete");
    }

    private static void administrators() throws Exception {
        CrudPanel<com.javarice.gwds.model.Administrator> p = panel("administrators");
        int before = rows(p);
        click(p.getAddButton(), w -> {
            setText(w, "Full Name", "UI Test Admin");
            setText(w, "E-mail Address", "rencejii@grovia.ph");
            press(w, "Add Administrator");
            expectError(w, "already registered", "duplicate admin e-mail rejected");
            setText(w, "E-mail Address", "ui.admin@grovia.ph");
            press(w, "Add Administrator");
        });
        com.javarice.gwds.model.Administrator a = find(sv.administrators.findAll(), x -> x.getFullName().equals("UI Test Admin"));
        check(a != null && rows(p) == before + 1, "CREATE: administrator added");
        select(p, a);
        click(p.getEditButton(), w -> {
            selectCombo(w, "Admin Level", o -> o.equals("Operations Manager"));
            press(w, "Save Changes");
        });
        check("Operations Manager".equals(a.getAdminLevel()) && tableValue(p, a, "Admin Level").equals("Operations Manager"),
                "UPDATE: admin level changed in table");
        select(p, a);
        click(p.getDeleteButton(), w -> press(w, "Delete"));
        check(sv.administrators.findById(a.getId()).isEmpty() && rows(p) == before, "DELETE: administrator removed");
        synced(p, "after delete");
    }

    private static void serviceAreas() throws Exception {
        CrudPanel<com.javarice.gwds.model.ServiceArea> p = panel("areas");
        int before = rows(p);
        click(p.getAddButton(), w -> {
            setText(w, "Barangay Name", "UI Test Barangay");
            setText(w, "Distance from Hub (km)", "abc");
            press(w, "Add Barangay");
            expectError(w, "must be a number", "non-numeric distance rejected");
            setText(w, "Distance from Hub (km)", "6.5");
            press(w, "Add Barangay");
        });
        com.javarice.gwds.model.ServiceArea a = find(sv.areas.findAll(), x -> x.getBarangay().equals("UI Test Barangay"));
        check(a != null && rows(p) == before + 1 && tableHas(p, "UI Test Barangay"), "CREATE: barangay added");
        // fee column: 50 + 12 * 6.5 = 128.00
        check(tableValue(p, a, "Standard Fee").equals(128.0), "READ: computed delivery fee shown (128.00)");
        select(p, a);
        click(p.getEditButton(), w -> {
            setText(w, "Distance from Hub (km)", "25");
            press(w, "Save Changes");
        });
        check(tableValue(p, a, "Coverage").equals("Outside Limit"), "UPDATE: barangay beyond 20 km marked Outside Limit");
        select(p, a);
        click(p.getDeleteButton(), w -> press(w, "Delete"));
        check(sv.areas.findById(a.getId()).isEmpty() && rows(p) == before, "DELETE: barangay removed");
        synced(p, "after delete");
    }

    private static void restocks() throws Exception {
        CrudPanel<com.javarice.gwds.model.RestockTransaction> p = panel("restocks");
        Product brown = find(sv.products.findAll(), x -> x.getName().equals("Brown Rice"));
        int stock = brown.getStockQuantity();
        int before = rows(p);
        click(p.getAddButton(), w -> {
            selectCombo(w, "Product", o -> o == brown);
            setText(w, "Quantity Received", "30");
            setText(w, "Unit Cost (₱)", "335");
            setText(w, "Restock Date", "2999-01-01");
            press(w, "Record Restock");
            expectError(w, "future", "future restock date rejected");
            setText(w, "Restock Date", java.time.LocalDate.now().toString());
            press(w, "Record Restock");
        });
        com.javarice.gwds.model.RestockTransaction r = find(sv.restocks.findAll(), x -> x.getProduct() == brown);
        check(r != null && rows(p) == before + 1, "CREATE: restock recorded in table");
        check(brown.getStockQuantity() == stock + 30, "CREATE: product stock increased by 30");
        select(p, r);
        click(p.getEditButton(), w -> {
            setText(w, "Quantity Received", "20");
            press(w, "Save Changes");
        });
        check(brown.getStockQuantity() == stock + 20 && tableValue(p, r, "Qty Added").equals(20), "UPDATE: restock corrected, stock adjusted");
        select(p, r);
        click(p.getDeleteButton(), w -> press(w, "Delete"));
        check(sv.restocks.findById(r.getId()).isEmpty() && brown.getStockQuantity() == stock, "DELETE: restock removed and stock reversed");
        synced(p, "after delete");
    }

    /** The administrator oversees orders: every order is listed and viewable, nothing can be changed. */
    private static void orders() throws Exception {
        CrudPanel<Order> p = panel("orders");
        check(rows(p) == sv.orders.findAll().size(), "READ: admin sees every order on the platform");
        check(edt(() -> !p.getAddButton().isVisible() && !p.getEditButton().isVisible() && !p.getDeleteButton().isVisible()
                && p.getExtraButtons().isEmpty()), "RBAC: admin Orders page has no add, edit, delete or status actions");
        Order o = sv.orders.findAll().get(0);
        select(p, o);
        click(p.getViewButton(), w -> {
            check(hasLabel(w, o.getCode()) && hasLabelContaining(w, "Line items"), "READ: order details with line items");
            shot(((JDialog) w).getRootPane(), "dialog-order-details");
            press(w, "Close");
        });
    }

    /** The administrator oversees deliveries: every delivery is listed and viewable, nothing can be changed. */
    private static void deliveries() throws Exception {
        CrudPanel<com.javarice.gwds.model.Delivery> p = panel("deliveries");
        check(rows(p) == sv.deliveries.findAll().size(), "READ: admin sees every delivery on the platform");
        check(edt(() -> !p.getAddButton().isVisible() && !p.getEditButton().isVisible() && !p.getDeleteButton().isVisible()
                && p.getExtraButtons().isEmpty()), "RBAC: admin Deliveries page has no schedule, edit, delete or status actions");
        com.javarice.gwds.model.Delivery d = sv.deliveries.findAll().get(0);
        select(p, d);
        click(p.getViewButton(), w -> {
            check(hasLabel(w, d.getCode()), "READ: delivery details open");
            press(w, "Close");
        });
    }

    private static void pricing() throws Exception {
        PricingPanel p = edt(() -> {
            frame.showPage("pricing");
            return (PricingPanel) frame.page("pricing");
        });
        JTextField max = byName(p, "Max Distance (km)", JTextField.class);
        edt(() -> {
            max.setText("0");
            return null;
        });
        click(byName(p, "pricing.saveSettings", AbstractButton.class));
        check(sv.settings.get().getMaxDistanceKm() == 20 && Toast.lastKind() == Toast.Kind.ERROR, "invalid max distance rejected");
        edt(() -> {
            max.setText("22");
            return null;
        });
        click(byName(p, "pricing.saveSettings", AbstractButton.class));
        check(sv.settings.get().getMaxDistanceKm() == 22, "UPDATE: delivery settings saved");
    }

    private static void emptyStates() throws Exception {
        MainFrame empty = edt(() -> {
            MainFrame f = new MainFrame(Services.empty());
            f.setLocation(40, 40);
            f.setVisible(true);
            return f;
        });
        Thread.sleep(400);
        for (String key : new String[]{"orders", "deliveries", "customers", "suppliers", "riders", "administrators", "areas"}) {
            String card = edt(() -> {
                empty.showPage(key);
                return ((CrudPanel<?>) empty.page(key)).getVisibleCard();
            });
            check("empty".equals(card), "READ: informative empty state shown for " + key);
        }
        edt(() -> {
            empty.showPage("orders");
            return null;
        });
        Thread.sleep(200);
        shot(empty.getRootPane(), "empty-state-orders");
        edt(() -> {
            empty.dispose();
            return null;
        });
    }

    // ================================================================== harness

    interface Body {
        void run() throws Exception;
    }

    /** F11 makes the console cover the whole monitor without a title bar; F11 again restores it. */
    private static void fullScreen() throws Exception {
        pressKey(java.awt.event.KeyEvent.VK_F11);
        Thread.sleep(400);
        check(edt(() -> frame.isUndecorated() && frame.isShowing()
                && frame.getBounds().equals(frame.getGraphicsConfiguration().getBounds())),
                "F11: console goes full screen (no title bar, whole monitor)");
        shot(frame.getRootPane(), "fullscreen");
        pressKey(java.awt.event.KeyEvent.VK_F11);
        Thread.sleep(400);
        check(edt(() -> !frame.isUndecorated() && frame.isShowing()), "F11 again: window and title bar come back");
        pressKey(java.awt.event.KeyEvent.VK_F11);
        Thread.sleep(400);
        pressKey(java.awt.event.KeyEvent.VK_ESCAPE);
        Thread.sleep(400);
        check(edt(() -> !frame.isUndecorated() && frame.isShowing()), "Esc also leaves full screen");
    }

    /**
     * Each role signs in to its own console with only its pages, and each page offers only the
     * actions that role may take. The client places an order through the real form.
     */
    @SuppressWarnings("unchecked")
    /** The administrator reads every report and sends feedback through the form. */
    private static void userReports() throws Exception {
        CrudPanel<com.javarice.gwds.model.IssueReport> p = panel("reports");
        check(rows(p) == sv.reports.findAll().size() && rows(p) > 0, "READ: admin sees every user report");
        check(edt(() -> !p.getAddButton().isVisible() && !p.getEditButton().isVisible() && !p.getDeleteButton().isVisible()),
                "Reports page has no add, edit or delete; only Send Feedback");
        com.javarice.gwds.model.IssueReport open = sv.reports.findAll().stream()
                .filter(r -> r.getStatus() == com.javarice.gwds.model.ReportStatus.OPEN).findFirst().orElseThrow();
        select(p, open);
        click(extra(p, "Send Feedback"), w -> {
            press(w, "Send Feedback");
            expectError(w, "feedback", "feedback is required");
            setText(w, "Feedback", "Thanks, we fixed the cart total.");
            selectCombo(w, "Status", s -> s == com.javarice.gwds.model.ReportStatus.RESOLVED);
            shot(((JDialog) w).getRootPane(), "dialog-report-feedback");
            press(w, "Send Feedback");
        });
        check(open.getStatus() == com.javarice.gwds.model.ReportStatus.RESOLVED
                && open.getFeedback().equals("Thanks, we fixed the cart total.")
                && tableValue(p, open, "Status").equals("Resolved"), "UPDATE: feedback sent and status shown in table");
        synced(p, "after feedback");
    }

    /** The administrator sees every account and resets a password; passwords themselves are never shown. */
    private static void allUsers() throws Exception {
        CrudPanel<com.javarice.gwds.model.User> p = panel("users");
        check(rows(p) == sv.auth.allAccounts().size(), "READ: admin sees every account");
        check(edt(() -> !p.getAddButton().isVisible() && !p.getEditButton().isVisible() && !p.getDeleteButton().isVisible()),
                "Users page has no add, edit or delete; only Reset Password");
        com.javarice.gwds.model.User rider = find(sv.auth.allAccounts(), u -> "rider".equals(u.getUsername()));
        check(tableValue(p, rider, "Username").equals("rider") && tableValue(p, rider, "Password").equals("Encrypted"),
                "READ: username shown, password never shown");
        select(p, rider);
        click(extra(p, "Reset Password"), w -> {
            setText(w, "New Password", "rider-ui1");
            setText(w, "Confirm Password", "different");
            press(w, "Reset Password");
            expectError(w, "do not match", "mismatched passwords rejected");
            setText(w, "Confirm Password", "rider-ui1");
            press(w, "Reset Password");
        });
        check(sv.auth.signIn("rider", "rider-ui1") == rider, "UPDATE: user signs in with the reset password");
        sv.auth.signOut();
    }

    private static void roleConsoles() throws Exception {
        Services rs = Services.withSampleData();
        Customer client = (Customer) rs.auth.signIn("client", "client123");
        com.javarice.gwds.model.Supplier supplier = rs.suppliers.findAll().stream()
                .filter(sp -> "supplier".equals(sp.getUsername())).findFirst().orElseThrow();
        com.javarice.gwds.model.Rider rider = rs.riders.findAll().stream()
                .filter(rd -> "rider".equals(rd.getUsername())).findFirst().orElseThrow();

        // client
        com.javarice.gwds.ui.ConsoleFrame cc = edt(() -> {
            com.javarice.gwds.ui.ConsoleFrame f = com.javarice.gwds.App.consoleFor(rs, client);
            f.setVisible(true);
            return f;
        });
        check(edt(() -> cc instanceof com.javarice.gwds.ui.ClientConsole && cc.page("shop") instanceof com.javarice.gwds.ui.pages.ClientShopPanel
                && cc.page("orders") != null && cc.page("membership") != null && cc.page("dashboard") == null
                && cc.page("pricing") == null && cc.page("customers") == null),
                "Client console: Shop & Purchase Orders, My Orders and Membership");
        com.javarice.gwds.ui.pages.ClientShopPanel shop = (com.javarice.gwds.ui.pages.ClientShopPanel) cc.page("shop");
        Product jasmine = find(rs.products.findAll(), x -> x.getName().equals("Jasmine Rice"));
        int before = rs.orders.ordersOf(client).size();
        edt(() -> {
            JTable cat = shop.getCatalogTable();
            for (int i = 0; i < cat.getRowCount(); i++) {
                if ("Jasmine Rice".equals(cat.getValueAt(i, 0))) {
                    cat.setRowSelectionInterval(i, i);
                    break;
                }
            }
            shop.getQtyField().setText("2");
            shop.getAddToCartButton().doClick();
            shop.getFulfillmentCombo().setSelectedItem(FulfillmentType.PICKUP);
            shop.getPlaceOrderButton().doClick();
            return null;
        });
        check(rs.orders.ordersOf(client).size() == before + 1 && rs.orders.ordersOf(client).get(0).getStatus() == OrderStatus.PENDING,
                "Client Shop: select product, Add to Cart, Place Purchase Order");
        edt(() -> {
            cc.showPage("orders");
            return null;
        });
        CrudPanel<Order> mine = (CrudPanel<Order>) cc.page("orders");
        check(edt(() -> !mine.getAddButton().isVisible() && !mine.getEditButton().isVisible() && !mine.getDeleteButton().isVisible()
                && mine.getModel().getRowCount() == rs.orders.ordersOf(client).stream()
                        .filter(o -> !o.getStatus().isFinished()).count()),
                "Client My Orders: active orders only, no add/edit/delete (ordering is on Shop)");
        CrudPanel<Order> past = edt(() -> {
            cc.showPage("history");
            return (CrudPanel<Order>) cc.page("history");
        });
        check(edt(() -> mine.getModel().getRowCount() + past.getModel().getRowCount() == rs.orders.ordersOf(client).size()
                && past.getModel().getRowCount() == rs.orders.ordersOf(client).stream()
                        .filter(o -> o.getStatus().isFinished()).count()),
                "Client Order History: finished orders only; together with My Orders it covers every order");
        check(edt(() -> past.getModel().getRowCount() > 0
                && past.getModel().getColumns().get(1).iconOf(past.getModel().getRow(0)) != null
                && past.getController().details(past.getModel().getRow(0)).getExtra() != null),
                "Client Order History: product photos appear in table rows and order item details");
        CrudPanel<com.javarice.gwds.model.IssueReport> myReports = edt(() -> {
            cc.showPage("reports");
            return (CrudPanel<com.javarice.gwds.model.IssueReport>) cc.page("reports");
        });
        int reportsBefore = rs.reports.reportsOf(client).size();
        click(myReports.getAddButton(), w -> {
            press(w, "Send Report");
            expectError(w, "subject", "report without subject rejected");
            selectCombo(w, "Category", c -> "Bug / App problem".equals(c));
            setText(w, "Subject", "Search box ignores accents");
            setText(w, "What happened?", "Searching for 'pina' does not find 'piña'.");
            press(w, "Send Report");
        });
        check(rs.reports.reportsOf(client).size() == reportsBefore + 1 && rows(myReports) == reportsBefore + 1
                && rs.reports.findAll().get(0).getStatus() == com.javarice.gwds.model.ReportStatus.OPEN,
                "Client Reports: files a report through the form; it reaches the admin as Open");
        Thread.sleep(300);
        shot(cc.getRootPane(), "console-client");
        edt(() -> {
            cc.dispose();
            return null;
        });

        // supplier
        rs.auth.signIn("supplier", "supplier123");
        com.javarice.gwds.ui.ConsoleFrame sc = edt(() -> {
            com.javarice.gwds.ui.ConsoleFrame f = com.javarice.gwds.App.consoleFor(rs, supplier);
            f.setVisible(true);
            return f;
        });
        edt(() -> {
            sc.showPage("products");
            return null;
        });
        CrudPanel<Product> myProducts = (CrudPanel<Product>) sc.page("products");
        check(edt(() -> sc instanceof com.javarice.gwds.ui.SupplierConsole && sc.page("dashboard") != null
                && sc.page("orders") != null && sc.page("restocks") != null && sc.page("reports") != null
                && sc.page("customers") == null && myProducts.getAddButton().isVisible() && myProducts.getEditButton().isVisible()
                && myProducts.getDeleteButton().isVisible() && myProducts.getModel().getRowCount() == rs.products.productsOf(supplier).size()),
                "Supplier console: Financial Dashboard, exclusive My Products (Add/Edit/Delete), Orders to Prepare, Restocks");
        CrudPanel<Order> prepare = (CrudPanel<Order>) sc.page("orders");
        edt(() -> {
            sc.showPage("orders");
            return null;
        });
        check(edt(() -> prepare.getModel().getRowCount() == rs.orders.ordersForSupplier(supplier).stream()
                        .filter(o -> !o.getStatus().isFinished()).count() && !prepare.getAddButton().isVisible()),
                "Supplier: Orders to Prepare lists only its active orders");
        CrudPanel<Order> supplierPast = edt(() -> {
            sc.showPage("history");
            return (CrudPanel<Order>) sc.page("history");
        });
        check(edt(() -> supplierPast.getModel().getRowCount() == rs.orders.ordersForSupplier(supplier).stream()
                        .filter(o -> o.getStatus().isFinished()).count()
                && supplierPast.getModel().getRowCount() + prepare.getModel().getRowCount() == rs.orders.ordersForSupplier(supplier).size()),
                "Supplier Order History: finished orders only; together with Orders to Prepare it covers every order");
        Order walkIn = rs.orders.ordersForSupplier(supplier).stream()
                .filter(o -> o.getStatus() == OrderStatus.PENDING || o.getStatus() == OrderStatus.PREPARING)
                .filter(o -> o.getDelivery() == null || o.getDelivery().getStatus() != DeliveryStatus.OUT_FOR_DELIVERY)
                .findFirst().orElseThrow();
        rs.orders.markDirectPurchase(supplier, walkIn.getId());
        int prepareBefore = edt(() -> {
            sc.showPage("orders");
            return prepare.getModel().getRowCount();
        });
        int pastBefore = edt(() -> supplierPast.getModel().getRowCount());
        select(prepare, walkIn);
        click(extra(prepare, "Complete Pickup"));
        check(edt(() -> prepare.getModel().getRowCount() == prepareBefore - 1 && prepare.getSelected() == null),
                "Supplier: Complete Pickup removes the order from Orders to Prepare at once");
        edt(() -> {
            sc.showPage("history");
            return null;
        });
        check(edt(() -> supplierPast.getModel().getRowCount() == pastBefore + 1),
                "Supplier: the completed order appears in Order History");
        check(edt(() -> {
            Order hist = supplierPast.getModel().getRow(0);
            CrudPanel<com.javarice.gwds.model.RestockTransaction> restocks =
                    (CrudPanel<com.javarice.gwds.model.RestockTransaction>) sc.page("restocks");
            sc.showPage("restocks");
            com.javarice.gwds.model.RestockTransaction rst = restocks.getModel().getRow(0);
            return supplierPast.getModel().getColumns().get(3).iconOf(hist) != null
                    && restocks.getModel().getColumns().get(2).iconOf(rst) != null
                    && restocks.getController().details(rst).getImage() != null;
        }), "Supplier History & Restocks: product photos appear in both table rows and details");
        edt(() -> {
            sc.showPage("chat");
            return null;
        });
        com.javarice.gwds.ui.pages.ChatPanel supChat = (com.javarice.gwds.ui.pages.ChatPanel) sc.page("chat");
        com.javarice.gwds.model.Administrator adminPeer = rs.administrators.findAll().get(0);
        edt(() -> {
            supChat.selectContact(adminPeer);
            supChat.getMessageInput().setText("UI check: escalation test to platform admin.");
            supChat.getSendButton().doClick();
            return null;
        });
        check(edt(() -> rs.chat.conversation(supplier, adminPeer).stream()
                .anyMatch(m -> m.getBody().contains("escalation test to platform admin"))),
                "Supplier Chat: can contact Administrator and send message");
        Thread.sleep(300);
        shot(sc.getRootPane(), "page-chat");
        edt(() -> {
            sc.showPage("orders");
            return null;
        });
        Thread.sleep(300);
        shot(sc.getRootPane(), "console-supplier");
        edt(() -> {
            sc.dispose();
            return null;
        });

        // rider
        rs.auth.signIn("rider", "rider123");
        com.javarice.gwds.ui.ConsoleFrame rc = edt(() -> {
            com.javarice.gwds.ui.ConsoleFrame f = com.javarice.gwds.App.consoleFor(rs, rider);
            f.setVisible(true);
            return f;
        });
        CrudPanel<com.javarice.gwds.model.Delivery> myDeliveries = ((com.javarice.gwds.ui.RiderConsole) rc).getDeliveriesPanel();
        check(edt(() -> rc instanceof com.javarice.gwds.ui.RiderConsole && rc.page("orders") == null && rc.page("dashboard") == null
                && rc.page("reports") != null
                && !myDeliveries.getAddButton().isVisible() && !myDeliveries.getEditButton().isVisible()
                && !myDeliveries.getDeleteButton().isVisible()
                && byName(rc.getContentPane(), "rider.status", JComboBox.class) != null
                && "Active Deliveries".equals(myDeliveries.getFilter().getSelectedItem())
                && myDeliveries.getModel().getRowCount() == rs.deliveries.assignedTo(rider).size()),
                "Rider console: Active Deliveries default filter + status dropdown + assigned deliveries only");
        int activeBefore = edt(() -> myDeliveries.getModel().getRowCount());
        com.javarice.gwds.model.Delivery inTransit = rs.deliveries.assignedTo(rider).stream()
                .filter(d -> d.getStatus() == DeliveryStatus.OUT_FOR_DELIVERY).findFirst().orElseThrow();
        select(myDeliveries, inTransit);
        click(extra(myDeliveries, "Mark Delivered"));
        check(edt(() -> myDeliveries.getModel().getRowCount() == activeBefore - 1 && myDeliveries.getSelected() == null),
                "Rider console: Mark Delivered removes completed row from Active Deliveries and clears selection");
        edt(() -> {
            myDeliveries.getFilter().setSelectedItem("Completed History");
            return null;
        });
        check(edt(() -> {
            CrudPanel<?> rp = (CrudPanel<?>) rc.page("products");
            return myDeliveries.getModel().getRowCount() == 1
                    && myDeliveries.getModel().getRow(0).getId() == inTransit.getId()
                    && myDeliveries.getModel().getColumns().get(2).iconOf(inTransit) != null
                    && myDeliveries.getController().details(inTransit).getExtra() != null
                    && rp != null && !rp.getAddButton().isVisible() && rp.getModel().getRowCount() > 0
                    && rp.getModel().getColumns().get(1).iconOf(rp.getModel().getRow(0)) != null;
        }), "Rider console: Completed History shows delivery item photos and read-only Products catalog shows photos");
        edt(() -> {
            myDeliveries.getFilter().setSelectedItem("Active Deliveries");
            return null;
        });
        Thread.sleep(300);
        shot(rc.getRootPane(), "console-rider");
        edt(() -> {
            rc.dispose();
            return null;
        });
        check(edt(() -> frame.page("riders") != null && frame.page("chat") instanceof com.javarice.gwds.ui.pages.ChatPanel),
                "Admin console: Riders and Messages pages registered");
        edt(() -> {
            frame.showPage("dashboard");
            byName(frame.getContentPane(), "app.themeToggle", AbstractButton.class).doClick();
            return null;
        });
        Thread.sleep(250);
        check(edt(() -> Theme.isDark()), "Theme: console toggle switches live to Dark Mode");
        shot(frame.getRootPane(), "page-dashboard-dark");
        edt(() -> {
            frame.showPage("orders");
            return null;
        });
        Thread.sleep(200);
        shot(frame.getRootPane(), "page-orders-dark");
        edt(() -> {
            frame.showPage("chat");
            return null;
        });
        Thread.sleep(250);
        shot(frame.getRootPane(), "page-chat-dark");
        // Verify booting a fresh console directly while Dark Mode is already active
        MainFrame darkBoot = edt(() -> {
            MainFrame mf = new MainFrame(sv);
            mf.setVisible(true);
            return mf;
        });
        Thread.sleep(300);
        check(edt(() -> {
            JLabel totalLbl = byName(darkBoot.getContentPane(), "admin.platformTotal", JLabel.class);
            java.awt.Color fg = totalLbl.getForeground();
            return fg.getRed() > 200 && fg.getGreen() > 200 && fg.getBlue() > 200;
        }), "Theme: fresh console opened in Dark Mode renders high-contrast light text");
        edt(() -> {
            darkBoot.dispose();
            byName(frame.getContentPane(), "app.themeToggle", AbstractButton.class).doClick();
            return null;
        });
        check(edt(() -> !Theme.isDark()), "Theme: console toggle restores Light Mode");
    }

    /** Verifies Option A UI polish, deep links, FulfillmentTimeline, Shop cart UX, and Dark-mode Toast contrast. */
    private static void optionAUpgrades() throws Exception {
        // 1. ID column renders without thousands separators
        check("1023".equals(com.javarice.gwds.ui.table.TableStyler.format(
                com.javarice.gwds.ui.table.Column.Kind.ID, 1023)),
                "TableStyler: Column.Kind.ID renders integer IDs without commas");

        // 2. FulfillmentTimeline & above-the-fold OrderLinesView in Order details
        Order sampleOrder = sv.orders.findAll().get(0);
        com.javarice.gwds.controller.RecordDetails details = edt(() -> new com.javarice.gwds.controller.OrderController(sv).details(sampleOrder));
        check(details.getHeaderWidget() != null
                && details.getHeaderWidget().get() instanceof com.javarice.gwds.ui.components.FulfillmentTimeline
                && details.isExtraFirst() && details.getExtra() != null,
                "Order details: renders FulfillmentTimeline header widget and above-the-fold OrderLinesView");

        // 3. Deep-link navigation from Admin dashboard to pre-filtered pages
        edt(() -> {
            frame.openPage("customers", "Pending Verification", null);
            return null;
        });
        CrudPanel<?> customers = (CrudPanel<?>) frame.page("customers");
        check(edt(() -> "Pending Verification".equals(customers.getFilter().getSelectedItem())),
                "Deep-link: openPage('customers', 'Pending Verification', null) applies filter preset");
        edt(() -> {
            frame.openPage("deliveries", "Unassigned", null);
            return null;
        });
        CrudPanel<?> deliveries = (CrudPanel<?>) frame.page("deliveries");
        check(edt(() -> "Unassigned".equals(deliveries.getFilter().getSelectedItem())),
                "Deep-link: openPage('deliveries', 'Unassigned', null) applies Unassigned filter");

        // 4. Top-bar Sync button & live rail badges present on ConsoleFrame
        check(edt(() -> byName(frame.getContentPane(), "app.sync", AbstractButton.class) != null),
                "ConsoleFrame: top-bar Sync button is wired");

        // 5. ClientShopPanel: Update Cart Qty preserves existing cart quantity & loadOrderIntoCart works
        Services shopSv = Services.withSampleData();
        Customer buyer = shopSv.customers.findAll().stream()
                .filter(c -> "client".equals(c.getUsername())).findFirst().orElseThrow();
        com.javarice.gwds.ui.pages.ClientShopPanel shop = edt(() -> new com.javarice.gwds.ui.pages.ClientShopPanel(shopSv, buyer));
        check(edt(() -> {
            JTable cat = byName(shop, "shop.catalog", JTable.class);
            JTextField qty = byName(shop, "shop.qty", JTextField.class);
            AbstractButton addBtn = byName(shop, "shop.addToCart", AbstractButton.class);
            cat.setRowSelectionInterval(0, 0);
            qty.setText("5");
            addBtn.doClick();
            cat.setRowSelectionInterval(1, 1);
            cat.setRowSelectionInterval(0, 0);
            return "5".equals(qty.getText().trim())
                    && "Update Cart Qty".equals(addBtn.getText());
        }), "ClientShopPanel: re-selecting a product already in cart keeps its qty (no overwrite-to-1)");
        Order pastOrder = shopSv.orders.ordersOf(buyer).stream().findFirst().orElseThrow();
        check(edt(() -> {
            shop.loadOrderIntoCart(pastOrder);
            JTable cartTbl = byName(shop, "shop.cart", JTable.class);
            return cartTbl.getRowCount() > 0;
        }), "ClientShopPanel: 1-click Reorder loads past order items directly into the Shop cart");

        // 6. PricingPanel live Cebu City Barangay fee schedule table renders active areas
        edt(() -> {
            frame.showPage("pricing");
            return null;
        });
        Thread.sleep(150);
        shot(frame.getRootPane(), "page-pricing");
        check(edt(() -> {
            JTable feeTable = byName(frame.page("pricing"), "pricing.previewTable", JTable.class);
            long activeAreas = sv.areas.findAll().stream()
                    .filter(com.javarice.gwds.model.ServiceArea::isActive).count();
            return feeTable != null && feeTable.getRowCount() >= activeAreas;
        }), "PricingPanel: displays live Cebu City barangay delivery fee schedule");

        // 7. Dark Mode Toast keeps white text (exempt from Theme.applyToTree inversion)
        check(edt(() -> {
            Theme.setMode(Theme.Mode.DARK);
            com.javarice.gwds.ui.components.Toast.success(frame, "Dark-mode toast contrast check");
            Theme.setMode(Theme.Mode.DARK);
            javax.swing.JLayeredPane lp = frame.getLayeredPane();
            boolean foundWhite = false;
            for (java.awt.Component comp : lp.getComponentsInLayer(javax.swing.JLayeredPane.POPUP_LAYER)) {
                if (comp instanceof com.javarice.gwds.ui.components.Toast t) {
                    for (java.awt.Component inner : t.getComponents()) {
                        if (inner instanceof JLabel lbl && java.awt.Color.WHITE.equals(lbl.getForeground())) {
                            foundWhite = true;
                        }
                    }
                }
            }
            com.javarice.gwds.ui.components.Toast.dismissAll(frame);
            Theme.setMode(Theme.Mode.LIGHT);
            return foundWhite;
        }), "Theme: Toast text remains white in Dark Mode");

        // 8. End-to-end Rider Delivered -> Order Completed -> Supplier Prepare shows only pending deliveries & History shows Completed
        Services flowSv = Services.withSampleData();
        Customer flowClient = flowSv.customers.findAll().stream()
                .filter(c -> "client".equals(c.getUsername())).findFirst().orElseThrow();
        com.javarice.gwds.model.Supplier flowSup = flowSv.suppliers.findAll().stream()
                .filter(s -> "supplier".equals(s.getUsername())).findFirst().orElseThrow();
        com.javarice.gwds.model.Rider flowRider = flowSv.riders.findAll().stream()
                .filter(r -> "rider".equals(r.getUsername())).findFirst().orElseThrow();
        Product flowProd = flowSv.products.productsOf(flowSup).get(0);
        flowSv.auth.signIn("client", "client123");
        com.javarice.gwds.service.OrderDraft fd = new com.javarice.gwds.service.OrderDraft();
        fd.setCustomer(flowClient);
        fd.setFulfillment(FulfillmentType.DELIVERY);
        fd.setArea(flowSv.areas.findAll().get(0));
        fd.setAddress("45 Colon St., Cebu City");
        fd.addLine(flowProd, 2);
        Order deliveredOrder = flowSv.orders.placeForClient(flowClient, fd);
        com.javarice.gwds.service.OrderDraft pd = new com.javarice.gwds.service.OrderDraft();
        pd.setCustomer(flowClient);
        pd.setFulfillment(FulfillmentType.DELIVERY);
        pd.setArea(flowSv.areas.findAll().get(0));
        pd.setAddress("88 Mango Ave., Cebu City");
        pd.addLine(flowProd, 1);
        Order pendingOrder = flowSv.orders.placeForClient(flowClient, pd);

        flowSv.auth.signIn("supplier", "supplier123");
        flowSv.orders.prepareAndAssignRider(flowSup, deliveredOrder.getId(), flowRider);
        flowSv.auth.signIn("rider", "rider123");
        flowSv.deliveries.riderUpdate(flowRider, deliveredOrder.getDelivery().getId(), DeliveryStatus.OUT_FOR_DELIVERY);
        flowSv.deliveries.riderUpdate(flowRider, deliveredOrder.getDelivery().getId(), DeliveryStatus.DELIVERED);

        flowSv.auth.signIn("supplier", "supplier123");
        com.javarice.gwds.ui.SupplierConsole flowSc = edt(() -> new com.javarice.gwds.ui.SupplierConsole(flowSv, flowSup));
        check(edt(() -> {
            CrudPanel<Order> supPending = (CrudPanel<Order>) flowSc.page("orders");
            CrudPanel<Order> supHist = (CrudPanel<Order>) flowSc.page("history");
            boolean pendingOnly = supPending.getModel().getRows().stream().noneMatch(o -> o.getId() == deliveredOrder.getId())
                    && supPending.getModel().getRows().stream().anyMatch(o -> o.getId() == pendingOrder.getId());
            supHist.getFilter().setSelectedItem("Completed");
            boolean inCompleted = false;
            for (int r = 0; r < supHist.getTable().getRowCount(); r++) {
                Order row = supHist.getModel().getRow(supHist.getTable().convertRowIndexToModel(r));
                if (row.getId() == deliveredOrder.getId() && row.getStatus() == OrderStatus.COMPLETED) {
                    inCompleted = true;
                    break;
                }
            }
            flowSc.dispose();
            return pendingOnly && inCompleted;
        }), "Supplier flow: delivered order moves directly to Order History (Completed), leaving only pending deliveries in Orders to Prepare");

        // 9. Luxury Dashboard UX: top-bar controls stay 1-click accessible, zero-count attention rows hidden,
        //    Command Palette (Ctrl+K) filters & jumps, and KPI StatCard navigates on click.
        edt(() -> {
            frame.showPage("dashboard");
            return null;
        });
        Thread.sleep(250);
        check(edt(() -> byName(frame.getContentPane(), "app.search", AbstractButton.class) != null
                && byName(frame.getContentPane(), "app.sync", AbstractButton.class) != null
                && byName(frame.getContentPane(), "app.themeToggle", AbstractButton.class) != null
                && byName(frame.getContentPane(), "app.signout", AbstractButton.class) != null),
                "ConsoleFrame: 1-click top-bar controls (Quick Jump, Sync, Theme, Sign out) are present");
        check(edt(() -> {
            Container attn = byName(frame.page("dashboard"), "admin.needsAttention", Container.class);
            if (attn == null) {
                return false;
            }
            StringBuilder labels = new StringBuilder();
            collect(attn, labels);
            String txt = labels.toString();
            return !txt.contains("Nothing waiting") && !txt.contains("0 Deliveries");
        }), "DashboardPanel: Needs attention feed suppresses zero-count filler alerts");
        edt(() -> {
            frame.openCommandPalette();
            return null;
        });
        check(edt(() -> {
            JDialog palDlg = null;
            JTextField q = null;
            for (Window owned : frame.getOwnedWindows()) {
                if (owned instanceof JDialog jd && jd.isVisible()) {
                    JTextField cand = byName(jd.getRootPane(), "app.palette.query", JTextField.class);
                    if (cand != null) {
                        palDlg = jd;
                        q = cand;
                        break;
                    }
                }
            }
            if (palDlg == null || q == null) {
                return false;
            }
            q.setText("Orders");
            q.postActionEvent();
            return !palDlg.isDisplayable() && frame.page("orders").isShowing();
        }), "ConsoleFrame: Quick Command Palette filters by keyword and navigates on Enter");
        edt(() -> {
            frame.showPage("dashboard");
            return null;
        });
        Thread.sleep(200);
        check(edt(() -> {
            Component stat = findStatCard(frame.page("dashboard"), "Registered Suppliers:");
            if (stat == null) {
                return false;
            }
            stat.dispatchEvent(new java.awt.event.MouseEvent(
                    stat, java.awt.event.MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 12, 12, 1, false));
            return frame.page("suppliers").isShowing();
        }), "DashboardPanel: interactive KPI StatCard click drills down to Suppliers page");
    }

    private static Component findStatCard(Container root, String accessiblePrefix) {
        for (Component c : root.getComponents()) {
            String acc = c.getAccessibleContext().getAccessibleName();
            if (acc != null && acc.startsWith(accessiblePrefix)) {
                return c;
            }
            if (c instanceof Container sub) {
                Component found = findStatCard(sub, accessiblePrefix);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /** Bundled product photos are found by product name and cropped to fill a tile. */
    private static void productPhotos() {
        check("fresh-eggs-large".equals(com.javarice.gwds.ui.components.ProductImages.fileName("Fresh Eggs (Large)")),
                "Product photos: file name comes from the product name");
        for (String name : new String[]{
                "Sinandomeng Rice", "Dinorado Rice", "Jasmine Rice", "Brown Rice",
                "Red Onion", "Native Garlic", "Tomato", "Mangosteen", "Imported Red Apples",
                "Beef Brisket", "Pork Liempo", "Pork Kasim", "Whole Dressed Chicken", "Fresh Eggs (Large)",
                "Cream Dory Fillet", "Fresh Shrimp (Suahe)", "Galunggong", "Dried Squid", "Fresh Bangus",
                "Refined Sugar", "All-Purpose Flour", "Soy Sauce 1L", "Cane Vinegar 1L", "Fresh Milk 1L"}) {
            check(com.javarice.gwds.ui.components.ProductImages.photo(name) != null,
                    "Product photos: " + name + " photo is bundled");
        }
        java.awt.image.BufferedImage c = com.javarice.gwds.ui.components.ProductImages.cover("Pork Liempo", 120, 80);
        check(c != null && c.getWidth() == 120 && c.getHeight() == 80, "Product photos: cover crop fills the tile exactly");
        java.awt.image.BufferedImage again = com.javarice.gwds.ui.components.ProductImages.cover("Pork Liempo", 120, 80);
        java.awt.image.BufferedImage resized = com.javarice.gwds.ui.components.ProductImages.cover("Pork Liempo", 140, 90);
        check(again == c && resized.getWidth() == 140 && resized.getHeight() == 90,
                "Product photos: same size reuses the cached copy, a new size replaces it");
        check(com.javarice.gwds.ui.components.ProductImages.photo("No Such Product") == null,
                "Product photos: a product without a photo falls back to the icon tile");
    }

    /** Sends a key press through the frame's key bindings, as the keyboard would. */
    private static void pressKey(int code) throws Exception {
        edt(() -> {
            javax.swing.JRootPane root = frame.getRootPane();
            javax.swing.KeyStroke ks = javax.swing.KeyStroke.getKeyStroke(code, 0);
            Object name = root.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW).get(ks);
            javax.swing.Action a = name == null ? null : root.getActionMap().get(name);
            if (a == null) {
                throw new IllegalStateException("no key binding for " + ks);
            }
            a.actionPerformed(new java.awt.event.ActionEvent(root, java.awt.event.ActionEvent.ACTION_PERFORMED, null));
            return null;
        });
    }

    private static void run(String name, Body body) {
        System.out.println("== " + name);
        try {
            body.run();
        } catch (Exception e) {
            FAILURES.add(name + ": unexpected " + e);
            e.printStackTrace();
        }
    }

    private static void check(boolean cond, String what) {
        if (cond) {
            passed++;
            System.out.println("  ok   " + what);
        } else {
            FAILURES.add(what);
            System.out.println("  FAIL " + what);
        }
    }

    private static <T> T edt(Callable<T> c) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> error = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(c.call());
            } catch (Exception e) {
                error.set(e);
            }
        });
        if (error.get() != null) {
            throw error.get();
        }
        return result.get();
    }

    @SuppressWarnings("unchecked")
    private static <T> CrudPanel<T> panel(String key) throws Exception {
        return edt(() -> {
            frame.showPage(key);
            return (CrudPanel<T>) frame.page(key);
        });
    }

    /** Clicks a button and handles the modal dialogs it opens, in order. */
    private static void click(AbstractButton button, Step... steps) throws Exception {
        Deque<Step> queue = new ArrayDeque<>(List.of(steps));
        Set<Window> seen = new HashSet<>();
        for (Window w : Window.getWindows()) {
            if (w instanceof JDialog && w.isShowing()) {
                seen.add(w);
            }
        }
        Timer timer = new Timer(120, null);
        timer.addActionListener(e -> {
            for (Window w : Window.getWindows()) {
                if (w instanceof JDialog && w.isShowing() && !seen.contains(w)) {
                    seen.add(w);
                    Step step = queue.poll();
                    if (step == null) {
                        FAILURES.add("unexpected dialog: " + ((JDialog) w).getTitle() + " " + allText(w));
                        System.out.println("  FAIL unexpected dialog: " + ((JDialog) w).getTitle() + " " + allText(w));
                        w.dispose();
                        return;
                    }
                    try {
                        step.handle(w);
                    } catch (Throwable t) {
                        FAILURES.add("dialog step failed: " + t);
                        System.out.println("  FAIL dialog step failed: " + t);
                        t.printStackTrace();
                        w.dispose();
                    }
                    if (w.isShowing()) {
                        // every step must close its dialog; never leave a modal window blocking the test
                        FAILURES.add("dialog left open: " + ((JDialog) w).getTitle());
                        System.out.println("  FAIL dialog left open: " + ((JDialog) w).getTitle());
                        w.dispose();
                    }
                    return;
                }
            }
        });
        timer.start();
        edt(() -> {
            button.doClick();
            return null;
        });
        timer.stop();
        if (!queue.isEmpty()) {
            check(false, queue.size() + " expected dialog(s) did not appear after clicking \"" + button.getText() + "\"");
        }
        Thread.sleep(60);
    }

    private static void expectError(Window w, String fragment, String what) {
        FormDialog d = (FormDialog) w;
        String err = d.getErrorText();
        check(!err.isEmpty() && err.toLowerCase().contains(fragment.toLowerCase()) && w.isShowing(),
                "Invalid input: " + what + " -> " + err.replaceAll("<[^>]+>", ""));
    }

    private static <T> T find(List<T> list, Predicate<T> p) {
        return list.stream().filter(p).findFirst().orElse(null);
    }

    private static <T> int rows(CrudPanel<T> p) throws Exception {
        return edt(() -> p.getModel().getRowCount());
    }

    private static <T> void select(CrudPanel<T> p, T record) throws Exception {
        boolean ok = edt(() -> {
            p.getSearchField().setText("");
            if (p.getFilter().getItemCount() > 0) {
                p.getFilter().setSelectedIndex(0);
            }
            return p.selectRecord(record);
        });
        if (!ok) {
            check(false, "could not select record in table");
        }
    }

    private static <T> void synced(CrudPanel<T> p, String when) throws Exception {
        boolean same = edt(() -> new HashSet<>(p.getModel().getRows()).equals(new HashSet<>(p.getController().loadAll()))
                && p.getModel().getRowCount() == p.getController().loadAll().size());
        check(same, "Table synchronized with in-memory collection " + when + " (" + p.getController().title() + ")");
    }

    private static <T> boolean tableHas(CrudPanel<T> p, String text) throws Exception {
        return edt(() -> {
            JTable t = p.getTable();
            for (int r = 0; r < t.getModel().getRowCount(); r++) {
                for (int c = 0; c < t.getModel().getColumnCount(); c++) {
                    if (text.equals(String.valueOf(t.getModel().getValueAt(r, c)))) {
                        return true;
                    }
                }
            }
            return false;
        });
    }

    private static <T> Object tableValue(CrudPanel<T> p, T record, String column) throws Exception {
        return edt(() -> {
            int r = p.getModel().indexOf(record);
            for (int c = 0; c < p.getModel().getColumnCount(); c++) {
                if (p.getModel().getColumnName(c).equals(column)) {
                    return p.getModel().getValueAt(r, c);
                }
            }
            return null;
        });
    }

    private static AbstractButton extra(CrudPanel<?> p, String label) throws Exception {
        return edt(() -> {
            for (AbstractButton b : p.getExtraButtons()) {
                if (b.getText().equals(label)) {
                    return b;
                }
            }
            throw new IllegalStateException("no extra action " + label);
        });
    }

    // ---- component lookup (called on the EDT inside dialog steps)

    private static <C> C byName(Container root, String name, Class<C> type) {
        for (Component c : root.getComponents()) {
            if (name.equals(c.getName()) && type.isInstance(c)) {
                return type.cast(c);
            }
            if (c instanceof Container) {
                C found = byName((Container) c, name, type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static Container root(Window w) {
        return ((JDialog) w).getRootPane();
    }

    private static void setText(Window w, String name, String value) {
        JTextComponent f = byName(root(w), name, JTextComponent.class);
        if (f == null) {
            throw new IllegalStateException("field not found: " + name);
        }
        f.setText(value);
    }

    private static String text(Window w, String name) {
        JTextComponent f = byName(root(w), name, JTextComponent.class);
        return f == null ? null : f.getText();
    }

    private static void setCombo(Window w, String name, Object value) {
        @SuppressWarnings("unchecked")
        JComboBox<Object> c = byName(root(w), name, JComboBox.class);
        if (c == null) {
            throw new IllegalStateException("combo not found: " + name);
        }
        c.setSelectedItem(value);
        c.getEditor().setItem(value);
    }

    private static void selectCombo(Window w, String name, Predicate<Object> p) {
        @SuppressWarnings("unchecked")
        JComboBox<Object> c = byName(root(w), name, JComboBox.class);
        if (c == null) {
            throw new IllegalStateException("combo not found: " + name);
        }
        for (int i = 0; i < c.getItemCount(); i++) {
            if (p.test(c.getItemAt(i))) {
                c.setSelectedIndex(i);
                return;
            }
        }
        throw new IllegalStateException("no matching item in combo " + name);
    }

    private static void press(Window w, String text) {
        AbstractButton b = buttonByText(root(w), text);
        if (b == null) {
            throw new IllegalStateException("button not found: " + text + " in " + allText(w));
        }
        b.doClick();
    }

    private static AbstractButton buttonByText(Container root, String text) {
        for (Component c : root.getComponents()) {
            if (c instanceof JButton && text.equals(((JButton) c).getText()) && c.isEnabled()) {
                return (AbstractButton) c;
            }
            if (c instanceof Container) {
                AbstractButton found = buttonByText((Container) c, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static String labelByName(Window w, String name) {
        JLabel l = byName(root(w), name, JLabel.class);
        return l == null ? "" : l.getText();
    }

    private static int tableRows(Window w, String name) {
        JTable t = byName(root(w), name, JTable.class);
        return t == null ? -1 : t.getRowCount();
    }

    private static boolean hasLabel(Window w, String text) {
        return allText(w).contains(text);
    }

    private static boolean hasLabelContaining(Window w, String fragment) {
        return allText(w).toLowerCase().contains(fragment.toLowerCase());
    }

    private static String allText(Window w) {
        StringBuilder sb = new StringBuilder();
        collect(((JDialog) w).getRootPane(), sb);
        return sb.toString().replaceAll("<[^>]+>", " ").replace("&amp;", "&");
    }

    private static void collect(Container c, StringBuilder sb) {
        for (Component child : c.getComponents()) {
            if (child instanceof JLabel) {
                sb.append(((JLabel) child).getText()).append(' ');
            } else if (child instanceof JCheckBox) {
                sb.append(((JCheckBox) child).getText()).append(' ');
            }
            if (child instanceof Container) {
                collect((Container) child, sb);
            }
        }
    }

    private static void shot(JRootPane root, String name) {
        try {
            Runnable r = () -> {
                BufferedImage img = new BufferedImage(root.getWidth(), root.getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D g = img.createGraphics();
                root.paint(g);
                g.dispose();
                try {
                    ImageIO.write(img, "png", new File(shots, name + ".png"));
                } catch (Exception e) {
                    System.out.println("  (screenshot failed: " + e + ")");
                }
            };
            if (SwingUtilities.isEventDispatchThread()) {
                r.run();
            } else {
                SwingUtilities.invokeAndWait(r);
            }
        } catch (Exception e) {
            System.out.println("  (screenshot failed: " + e + ")");
        }
    }
}
