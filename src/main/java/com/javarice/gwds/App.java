package com.javarice.gwds;

import com.javarice.gwds.service.Services;
import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.User;
import com.javarice.gwds.ui.ClientConsole;
import com.javarice.gwds.ui.ConsoleFrame;
import com.javarice.gwds.ui.MainFrame;
import com.javarice.gwds.ui.RiderConsole;
import com.javarice.gwds.ui.SupplierConsole;
import com.javarice.gwds.ui.SplashScreen;
import com.javarice.gwds.ui.theme.Theme;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * Entry point of Grovia, the Grocery Wholesale Distribution System.
 * Native Java Swing desktop application; data is saved in MySQL (XAMPP), or kept in memory in
 * demo mode when MySQL is not available.
 */
public final class App {

    private App() {
    }

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        SwingUtilities.invokeLater(() -> {
            Theme.install();
            openData();
        });
    }

    /** Splash while MySQL is reached (and started if needed) and the data loads; then sign-in. */
    static void openData() {
        SplashScreen splash = new SplashScreen();
        splash.start();
        long shownAt = System.currentTimeMillis();
        new SwingWorker<Services, String>() {
            @Override
            protected Services doInBackground() throws Exception {
                Services services = Startup.openDatabase(this::publish);
                // keep the splash readable for ~1.4 s even when loading is instant
                Thread.sleep(Math.max(0, 1400 - (System.currentTimeMillis() - shownAt)));
                return services;
            }

            @Override
            protected void process(java.util.List<String> statuses) {
                splash.setStatus(statuses.get(statuses.size() - 1));
            }

            @Override
            protected void done() {
                try {
                    Services services = get();
                    splash.finish(() -> showLogin(services));
                } catch (java.util.concurrent.ExecutionException e) {
                    splash.dispose();
                    offerChoices(e.getCause() instanceof Startup.Failure ? e.getCause().getMessage()
                            : "Grovia could not start: " + e.getCause());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    splash.dispose();
                }
            }
        }.execute();
    }

    /** MySQL is not available: try again, run on unsaved sample data, or quit. */
    private static void offerChoices(String reason) {
        String message = wrap(reason, 72) + "\n\n"
                + "Retry: start MySQL in the XAMPP Control Panel, then click Retry.\n"
                + "Use demo mode: run on sample data that is NOT saved when Grovia closes.";
        Object[] options = {"Retry", "Use demo mode", "Quit"};
        int choice = JOptionPane.showOptionDialog(null, message, "Grovia: MySQL is not available",
                JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
        if (choice == 0) {
            openData();
        } else if (choice == 1) {
            showLogin(Services.withSampleData());
        } else {
            System.exit(0);
        }
    }

    /** Breaks a long message into lines of at most {@code width} characters, at spaces. */
    static String wrap(String text, int width) {
        StringBuilder out = new StringBuilder();
        int lineStart = 0;
        for (String word : text.split(" ")) {
            if (out.length() - lineStart + word.length() > width && out.length() > lineStart) {
                out.append('\n');
                lineStart = out.length();
            } else if (out.length() > lineStart) {
                out.append(' ');
            }
            out.append(word);
        }
        return out.toString();
    }

    /** Sign-in window; a successful sign-in opens that role's console, and Sign out comes back here. */
    static void showLogin(Services services) {
        services.enableStrictSession();
        new com.javarice.gwds.ui.LoginFrame(services, user -> {
            ConsoleFrame frame = consoleFor(services, user);
            frame.setOnSignOut(() -> {
                services.auth.signOut();
                frame.dispose();
                com.javarice.gwds.ui.common.UiAsync.syncAndRefresh(services, () -> showLogin(services));
            });
            frame.setVisible(true);
        }).setVisible(true);
    }

    /** Each role gets its own console, so a page it may not use never exists in its window. */
    public static ConsoleFrame consoleFor(Services services, User user) {
        if (user instanceof Administrator) {
            return new MainFrame(services, (Administrator) user);
        }
        if (user instanceof Customer) {
            return new ClientConsole(services, (Customer) user);
        }
        if (user instanceof Supplier) {
            return new SupplierConsole(services, (Supplier) user);
        }
        if (user instanceof Rider) {
            return new RiderConsole(services, (Rider) user);
        }
        throw new IllegalStateException("No console for role " + user.getRole());
    }
}
