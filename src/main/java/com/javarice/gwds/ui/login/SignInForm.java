package com.javarice.gwds.ui.login;

import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.ModernPasswordField;
import com.javarice.gwds.ui.components.ModernTextField;
import com.javarice.gwds.ui.components.PrimaryButton;
import com.javarice.gwds.ui.components.WrapText;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.ui.theme.ThemeTypography;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Toolkit;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.List;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * Right side of the sign-in window: the credential form on warm alabaster/ivory (#FAF9F6),
 * constrained to 380 px max width. It collects input and shows errors; the caller decides what
 * "sign in" means.
 */
public class SignInForm extends JPanel implements Theme.Themed {

    private static final int MAX_WIDTH = 380;

    private final ModernTextField username = new ModernTextField("");
    private final ModernPasswordField password = new ModernPasswordField();
    private final WrapText error = new WrapText("", Theme.font(Font.BOLD, 12), Theme.dangerText());
    private final JLabel caps = new JLabel("Caps Lock is on");
    private final JLabel heading = new JLabel("Welcome back");
    private final JLabel subtitle = new JLabel("Sign in to your Grovia workspace");
    private final List<JLabel> fieldLabels = new java.util.ArrayList<>();
    private final PrimaryButton submit = new PrimaryButton("Sign in");
    private final AppButton createAccount = new AppButton("Create an account", AppButton.Variant.SECONDARY);

    public SignInForm() {
        super(new GridBagLayout());
        setOpaque(false);

        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));

        heading.setName("login.heading");
        heading.setFont(Theme.font(Font.BOLD, 26));

        subtitle.setName("login.subtitle");
        subtitle.setFont(Theme.font(Font.PLAIN, 13));

        username.setName("login.username");
        username.setPlaceholder("Enter your username");
        username.getAccessibleContext().setAccessibleName("Username");
        password.setName("login.password");
        password.setPlaceholder("Enter your password");
        password.getAccessibleContext().setAccessibleName("Password");
        username.setFont(Theme.font(Font.PLAIN, 14));
        password.setFont(Theme.font(Font.PLAIN, 14));

        caps.setFont(Theme.font(Font.BOLD, 11));
        caps.setForeground(Theme.warningText());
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
        createAccount.setName("login.signup");

        add(col, heading, 0);
        add(col, subtitle, 4);
        add(col, field("Username", username), 24);
        add(col, field("Password", password), 18);
        add(col, caps, 6);
        add(col, error, 6);
        add(col, stretch(submit, 44), 20);
        add(col, stretch(createAccount, 40), 10);

        col.setPreferredSize(new Dimension(MAX_WIDTH, col.getPreferredSize().height));
        col.setMaximumSize(new Dimension(MAX_WIDTH, Integer.MAX_VALUE));
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        add(col, c);
        refreshTheme();
    }

    @Override
    public final void refreshTheme() {
        heading.setForeground(Theme.text());
        subtitle.setForeground(Theme.muted());
        Color lblColor = Theme.isDark() ? com.javarice.gwds.ui.theme.ThemePalette.ON_DARK_MUTED : new Color(0x334155);
        for (JLabel l : fieldLabels) {
            l.setForeground(lblColor);
        }
        error.setForeground(Theme.dangerText());
        caps.setForeground(Theme.warningText());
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

    private JComponent field(String text, JComponent input) {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setOpaque(false);
        JLabel l = new JLabel(text);
        l.setFont(semiBoldSans(12));
        l.setLabelFor(input);
        fieldLabels.add(l);
        p.add(l, BorderLayout.NORTH);
        p.add(stretch(input, 42), BorderLayout.CENTER);
        p.setMaximumSize(new Dimension(MAX_WIDTH, p.getPreferredSize().height));
        return p;
    }

    private static Font semiBoldSans(int size) {
        List<String> fonts = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        if (fonts.contains("Segoe UI Semibold")) {
            return new Font("Segoe UI Semibold", Font.PLAIN, size);
        }
        return ThemeTypography.heading(size);
    }

    private static JComponent stretch(JComponent c, int h) {
        c.setPreferredSize(new Dimension(MAX_WIDTH, h));
        c.setMaximumSize(new Dimension(MAX_WIDTH, h));
        return c;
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

    public AppButton createAccountButton() {
        return createAccount;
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
