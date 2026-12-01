package com.javarice.gwds.ui.login;

import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.Glyphs;
import com.javarice.gwds.ui.components.ModernPasswordField;
import com.javarice.gwds.ui.components.ModernTextField;
import com.javarice.gwds.ui.components.PrimaryButton;
import com.javarice.gwds.ui.components.RoundedPanel;
import com.javarice.gwds.ui.components.WrapText;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.ui.theme.ThemePalette;
import com.javarice.gwds.ui.theme.ThemeTypography;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Toolkit;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

/**
 * Right side of the sign-in window: the credential form, centred on white and at most 380 px
 * wide. It only collects input and shows errors; the caller decides what "sign in" means.
 */
public class SignInForm extends JPanel {

    private static final int MAX_WIDTH = 380;

    private final ModernTextField username = new ModernTextField("");
    private final ModernPasswordField password = new ModernPasswordField();
    private final WrapText error = new WrapText("", Theme.font(Font.BOLD, 12), Theme.DANGER);
    private final JLabel caps = new JLabel("Caps Lock is on");
    private final PrimaryButton submit = new PrimaryButton("Sign in");
    private final AppButton autofill = new AppButton("Admin", AppButton.Variant.SECONDARY);
    private final WrapText note = new WrapText("", Theme.font(Font.PLAIN, 12), Theme.PLACEHOLDER);

    /**
     * @param demoAccounts one {role label, username, password} per demo account; the first is
     *                     filled by the button the automated UI test clicks
     */
    public SignInForm(String[][] demoAccounts) {
        super(new GridBagLayout());
        setBackground(Theme.SURFACE);

        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("Welcome back");
        title.setFont(ThemeTypography.heading(28));
        title.setForeground(Theme.TEXT);
        JLabel sub = new JLabel("Sign in to the Grovia wholesale console.");
        sub.setFont(Theme.font(Font.PLAIN, 14));
        sub.setForeground(Theme.MUTED);

        username.setName("login.username");
        username.setPlaceholder("Enter your username");
        username.getAccessibleContext().setAccessibleName("Username");
        password.setName("login.password");
        password.setPlaceholder("Enter your password");
        password.getAccessibleContext().setAccessibleName("Password");
        username.setFont(Theme.font(Font.PLAIN, 14));
        password.setFont(Theme.font(Font.PLAIN, 14));

        caps.setFont(Theme.font(Font.BOLD, 11));
        caps.setForeground(Theme.WARNING);
        caps.setVisible(false);
        password.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                updateCaps();
            }
        });

        error.setName("login.error");
        error.setVisible(false);
        submit.setName("login.submit");
        submit.setFont(Theme.font(Font.BOLD, 14));

        JComponent demo = demoBar(demoAccounts);
        note.setName("login.note");

        add(col, badge(), 0);
        add(col, title, 18);
        add(col, sub, 6);
        add(col, field("Username", username), 32);
        add(col, field("Password", password), 18);
        add(col, caps, 6);
        add(col, error, 6);
        add(col, stretch(submit, 44), 18);
        add(col, demo, 20);
        add(col, note, 28);

        col.setPreferredSize(new Dimension(MAX_WIDTH, col.getPreferredSize().height));
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        add(col, c);
    }

    private static void add(JPanel col, JComponent c, int gapAbove) {
        if (gapAbove > 0) {
            col.add(Box.createVerticalStrut(gapAbove));
        }
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        if (c.getMaximumSize().width < MAX_WIDTH) {
            c.setMaximumSize(new Dimension(MAX_WIDTH, c.getPreferredSize().height));
        }
        col.add(c);
    }

    private static JComponent field(String text, JComponent input) {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setOpaque(false);
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(Font.BOLD, 13));
        l.setForeground(Theme.TEXT);
        l.setLabelFor(input);
        p.add(l, BorderLayout.NORTH);
        p.add(stretch(input, 42), BorderLayout.CENTER);
        p.setMaximumSize(new Dimension(MAX_WIDTH, p.getPreferredSize().height));
        return p;
    }

    private static JComponent stretch(JComponent c, int h) {
        c.setPreferredSize(new Dimension(MAX_WIDTH, h));
        c.setMaximumSize(new Dimension(MAX_WIDTH, h));
        return c;
    }

    /** Warm gold tile with a lock, above the heading. */
    private static JComponent badge() {
        JComponent b = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                ThemeTypography.smooth(g2);
                g2.setColor(ThemePalette.YELLOW_TINT);
                g2.fillRoundRect(0, 0, 44, 44, Theme.ARC_CARD, Theme.ARC_CARD);
                g2.setColor(ThemePalette.YELLOW_BORDER);
                g2.drawRoundRect(0, 0, 43, 43, Theme.ARC_CARD, Theme.ARC_CARD);
                Glyphs.of("lock", ThemePalette.AMBER_TEXT, 20).paintIcon(this, g2, 12, 12);
                g2.dispose();
            }
        };
        Dimension d = new Dimension(44, 44);
        b.setPreferredSize(d);
        b.setMaximumSize(d);
        return b;
    }

    /**
     * Demo accounts with one-click fill, for quick project demos: one button per role. The first
     * account's button is named "login.autofill" (the automated UI test uses it).
     */
    private JComponent demoBar(String[][] accounts) {
        RoundedPanel bar = new RoundedPanel(new BorderLayout(0, 10), ThemePalette.YELLOW_WASH, ThemePalette.YELLOW_BORDER,
                Theme.ARC_CARD, 12);
        JPanel head = new JPanel(new BorderLayout(8, 0));
        head.setOpaque(false);
        JLabel title = new JLabel("Demo accounts");
        title.setFont(Theme.font(Font.BOLD, 12));
        title.setForeground(Theme.TEXT);
        title.setIcon(Glyphs.of("user", ThemePalette.AMBER_TEXT, 14));
        title.setIconTextGap(6);
        JLabel creds = new JLabel(accounts[0][1] + " / " + accounts[0][2]);
        creds.setFont(ThemeTypography.mono(Font.PLAIN, 12));
        creds.setForeground(Theme.MUTED);
        head.add(title, BorderLayout.WEST);
        head.add(creds, BorderLayout.EAST);
        JPanel buttons = new JPanel(new java.awt.GridLayout(1, accounts.length, 6, 0));
        buttons.setOpaque(false);
        for (int i = 0; i < accounts.length; i++) {
            String[] a = accounts[i];
            AppButton b = i == 0 ? autofill : new AppButton(a[0], AppButton.Variant.SECONDARY);
            b.setText(a[0]);
            b.setFont(Theme.font(Font.BOLD, 12));
            b.setName(i == 0 ? "login.autofill" : "login.autofill." + a[0].toLowerCase());
            b.setToolTipText("Fill in the " + a[0].toLowerCase() + " demo account");
            b.getAccessibleContext().setAccessibleName("Fill in the " + a[0].toLowerCase() + " demo account");
            b.addActionListener(e -> {
                username.setText(a[1]);
                password.setText(a[2]);
                creds.setText(a[1] + " / " + a[2]);
                clearError();
                submit.requestFocusInWindow();
            });
            buttons.add(b);
        }
        bar.add(head, BorderLayout.NORTH);
        bar.add(buttons, BorderLayout.CENTER);
        bar.setMaximumSize(new Dimension(MAX_WIDTH, bar.getPreferredSize().height));
        return bar;
    }

    private void updateCaps() {
        try {
            caps.setVisible(Toolkit.getDefaultToolkit().getLockingKeyState(KeyEvent.VK_CAPS_LOCK));
        } catch (UnsupportedOperationException ignored) {
            caps.setVisible(false); // the platform cannot report it
        }
    }

    // ---------------------------------------------------------------- API for the controller

    public PrimaryButton submitButton() {
        return submit;
    }

    public String username() {
        return username.getText();
    }

    public String password() {
        return new String(password.getPassword());
    }

    /** Shows the error, clears the password and moves focus to the field to correct. */
    public void showError(String message, boolean usernameProblem) {
        error.setText(message);
        error.setVisible(true);
        error.getAccessibleContext().setAccessibleName("Error: " + message);
        password.setText("");
        (usernameProblem ? username : password).requestFocusInWindow();
        revalidate();
        repaint();
    }

    /** The line under the demo accounts: where records are kept (MySQL or memory only). */
    public void setFootnote(String text) {
        note.setText(text);
        revalidate();
    }

    public void clearError() {
        error.setVisible(false);
        error.setText("");
    }

    public String errorText() {
        return error.isVisible() ? error.getText() : "";
    }

    /** Focus the first empty field when the window opens. */
    public void focusFirst() {
        username.requestFocusInWindow();
    }
}
