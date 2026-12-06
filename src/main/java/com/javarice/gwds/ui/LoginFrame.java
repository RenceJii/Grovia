package com.javarice.gwds.ui;

import com.javarice.gwds.model.User;
import com.javarice.gwds.service.AuthService;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.Brand;
import com.javarice.gwds.ui.components.FullScreen;
import com.javarice.gwds.ui.components.ThemeToggleButton;
import com.javarice.gwds.ui.login.ShowcasePanel;
import com.javarice.gwds.ui.login.SignInForm;
import com.javarice.gwds.ui.login.SignUpForm;
import com.javarice.gwds.ui.theme.Theme;
import java.awt.AlphaComposite;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Toolkit;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLayer;
import javax.swing.JPanel;
import javax.swing.Timer;
import javax.swing.plaf.LayerUI;

/**
 * Sign-in window and its controller: a 55 / 45 split of {@link ShowcasePanel} (minimal brand
 * canvas on Deep Slate Navy with ambient radial glow) and {@link SignInForm} / {@link SignUpForm}
 * (credentials on white with smooth entrance motion). Signing in goes through {@link AuthService}.
 */
public class LoginFrame extends JFrame {

    private final Services services;
    private final Consumer<User> onSignedIn;
    private final ShowcasePanel showcase = new ShowcasePanel();
    private final SignInForm form = new SignInForm();
    private final SignUpForm signUpForm;
    private final CardLayout authCards = new CardLayout();
    private final JPanel authPanel = new JPanel(authCards);
    private final EntranceLayerUI entrance = new EntranceLayerUI();

    public LoginFrame(Services services, Consumer<User> onSignedIn) {
        super("Sign in to Grovia");
        this.services = services;
        this.onSignedIn = onSignedIn;
        this.signUpForm = new SignUpForm(services);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setIconImages(Brand.windowIcons());
        setMinimumSize(new Dimension(1040, 700));
        setSize(1200, 760);
        setLocationRelativeTo(null);

        authPanel.setOpaque(false);
        authPanel.add(form, "signin");
        authPanel.add(signUpForm, "signup");

        JPanel rightTop = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 8, 0));
        rightTop.setOpaque(false);
        rightTop.setBorder(new javax.swing.border.EmptyBorder(16, 20, 0, 20));
        if (services.savesToDatabase() && services.database() != null) {
            com.javarice.gwds.ui.components.AppButton mysqlLive =
                    new com.javarice.gwds.ui.components.AppButton("MySQL Live", com.javarice.gwds.ui.components.AppButton.Variant.SECONDARY).compact();
            mysqlLive.setName("login.mysqlLive");
            mysqlLive.setToolTipText("Inspect live MySQL tables or open phpMyAdmin");
            mysqlLive.addActionListener(e -> com.javarice.gwds.ui.components.LiveDatabaseDialog.open(this, services.database()));
            rightTop.add(mysqlLive);
        }
        ThemeToggleButton themeToggle = new ThemeToggleButton();
        themeToggle.setName("login.themeToggle");
        rightTop.add(themeToggle);

        JPanel rightShell = new JPanel(new java.awt.BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Theme.paintCanvas((Graphics2D) g, getWidth(), getHeight());
            }
        };
        rightShell.add(rightTop, java.awt.BorderLayout.NORTH);
        rightShell.add(new JLayer<>(authPanel, entrance), java.awt.BorderLayout.CENTER);

        JPanel root = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        c.gridx = 0;
        c.weightx = 0.55;
        root.add(showcase, c);
        c.gridx = 1;
        c.weightx = 0.45;
        root.add(rightShell, c);
        // equal preferred widths so GridBagLayout splits purely by weight (55 / 45)
        for (java.awt.Component part : root.getComponents()) {
            part.setPreferredSize(new Dimension(10, 10));
        }
        setContentPane(root);

        form.submitButton().addActionListener(e -> attempt());
        form.createAccountButton().addActionListener(e -> {
            form.clearError();
            authCards.show(authPanel, "signup");
            getRootPane().setDefaultButton(signUpForm.submitButton());
            signUpForm.focusFirst();
        });
        Runnable returnToSignIn = () -> {
            signUpForm.clearError();
            authCards.show(authPanel, "signin");
            getRootPane().setDefaultButton(form.submitButton());
            form.focusFirst();
        };
        signUpForm.backButton().addActionListener(e -> returnToSignIn.run());
        signUpForm.registerKeyboardAction(e -> returnToSignIn.run(),
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        signUpForm.submitButton().addActionListener(e -> attemptSignUp());
        getRootPane().setDefaultButton(form.submitButton());
        FullScreen.install(this);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                entrance.play();
                form.focusFirst();
            }

            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                stopAnimations();
            }
        });
    }

    @Override
    public void dispose() {
        stopAnimations();
        super.dispose();
    }

    private void stopAnimations() {
        showcase.stopAnimation();
        entrance.stop();
    }

    private void attempt() {
        String u = form.username();
        String p = form.password();
        com.javarice.gwds.ui.common.UiAsync.run(this, services.savesToDatabase(),
                () -> {
                    if (services.savesToDatabase()) {
                        services.syncFromDatabase();
                    }
                    return services.auth.signIn(u, p);
                },
                user -> {
                    form.clearError();
                    dispose();
                    onSignedIn.accept(user);
                },
                ex -> {
                    form.showError(ex.getMessage(), AuthService.USERNAME.equals(ex.getField()));
                    Toolkit.getDefaultToolkit().beep();
                },
                null,
                form.submitButton(), form.createAccountButton());
    }

    private void attemptSignUp() {
        String role = signUpForm.selectedRole();
        String uname = signUpForm.username();
        String pwd = signUpForm.password();
        com.javarice.gwds.model.Customer clientDraft = SignUpForm.ROLE_CLIENT.equals(role) ? signUpForm.toClientDraft() : null;
        com.javarice.gwds.model.Supplier supplierDraft = SignUpForm.ROLE_SUPPLIER.equals(role) ? signUpForm.toSupplierDraft() : null;
        com.javarice.gwds.model.Rider riderDraft = (!SignUpForm.ROLE_CLIENT.equals(role) && !SignUpForm.ROLE_SUPPLIER.equals(role))
                ? signUpForm.toRiderDraft() : null;
        com.javarice.gwds.ui.common.UiAsync.run(this, services.savesToDatabase(),
                () -> {
                    if (services.savesToDatabase()) {
                        services.syncFromDatabase();
                    }
                    if (clientDraft != null) {
                        services.auth.registerClient(clientDraft, uname, pwd);
                    } else if (supplierDraft != null) {
                        services.auth.registerSupplier(supplierDraft, uname, pwd);
                    } else {
                        services.auth.registerRider(riderDraft, uname, pwd);
                    }
                    return services.auth.signIn(uname, pwd);
                },
                signedIn -> {
                    signUpForm.clearError();
                    dispose();
                    onSignedIn.accept(signedIn);
                },
                ex -> {
                    signUpForm.showError(ex.getMessage());
                    Toolkit.getDefaultToolkit().beep();
                },
                null,
                signUpForm.submitButton(), signUpForm.backButton());
    }

    /** Text shown in the error line after a failed sign-in (used by the automated UI test). */
    public String getErrorText() {
        return form.errorText();
    }

    /** Smooth 220 ms ease-out fade-in (alpha 0 -> 1) and upward slide (14 px -> 0 px) at 60 fps. */
    private static final class EntranceLayerUI extends LayerUI<JComponent> {
        private static final long DURATION_MS = 220L;
        private static final int SLIDE_PX = 14;

        private JComponent layer;
        private long startTime;
        private float progress = 1f;
        private final Timer timer = new Timer(16, e -> step());

        EntranceLayerUI() {
            timer.setCoalesce(true);
        }

        @Override
        public void installUI(JComponent c) {
            super.installUI(c);
            layer = c;
        }

        void play() {
            progress = 0f;
            startTime = System.currentTimeMillis();
            timer.restart();
            if (layer != null) {
                layer.repaint();
            }
        }

        void stop() {
            timer.stop();
        }

        private void step() {
            long elapsed = System.currentTimeMillis() - startTime;
            float t = Math.min(1f, elapsed / (float) DURATION_MS);
            progress = 1f - (float) Math.pow(1f - t, 3); // cubic ease-out
            if (t >= 1f) {
                progress = 1f;
                timer.stop();
            }
            if (layer != null) {
                layer.repaint();
            }
        }

        @Override
        public void paint(Graphics g, JComponent c) {
            if (progress >= 1f) {
                super.paint(g, c);
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.paintCanvas(g2, c.getWidth(), c.getHeight());
            float alpha = Math.max(0f, Math.min(1f, progress));
            int dy = Math.round(SLIDE_PX * (1f - progress));
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            g2.translate(0, dy);
            super.paint(g2, c);
            g2.dispose();
        }
    }
}
