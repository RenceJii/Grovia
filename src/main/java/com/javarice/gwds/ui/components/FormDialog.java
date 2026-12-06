package com.javarice.gwds.ui.components;

import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.theme.Theme;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.KeyEvent;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.border.EmptyBorder;

/**
 * Modal dialog hosting a create / edit form. The save action runs the service call;
 * if it throws a ValidationException the message is shown inline and the dialog stays open.
 */
public class FormDialog extends JDialog {

    /** Work performed when the user presses the save button. */
    public interface SaveAction {
        void save() throws ValidationException;
    }

    private final JPanel errorBanner;
    private final JLabel errorLabel;
    private final AppButton cancelButton;
    private final AppButton saveButton;
    private final String saveButtonLabel;
    private final FormPanel form;
    private SaveAction action;
    private boolean saving;
    private boolean async;
    private boolean saved;

    public FormDialog(Window owner, String title, String subtitle, JComponent form, String saveLabel) {
        super(owner, title, ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.surface());

        JPanel header = new JPanel(new BorderLayout(0, 4)) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                g2.setPaint(new java.awt.GradientPaint(0f, 0f, Theme.ACCENT, getWidth(), 0f, Theme.ACCENT_HOVER));
                g2.fillRect(0, 0, getWidth(), 4);
                g2.dispose();
            }
        };
        header.setBackground(Theme.surface());
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.border()), new EmptyBorder(20, 24, 14, 24)));
        JLabel t = new JLabel(title);
        t.setFont(Theme.display(22));
        t.setForeground(Theme.text());
        JLabel s = new JLabel(subtitle);
        s.setFont(Theme.font(Font.PLAIN, 12));
        s.setForeground(Theme.muted());
        header.add(t, BorderLayout.NORTH);
        header.add(s, BorderLayout.CENTER);

        errorLabel = new JLabel();
        errorLabel.setName("form.error");
        errorLabel.setForeground(Theme.dangerText());
        errorLabel.setFont(Theme.font(Font.BOLD, 12));
        errorBanner = new JPanel(new BorderLayout());
        errorBanner.setBackground(Theme.dangerBg());
        errorBanner.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 0, 0, Theme.dangerText()), new EmptyBorder(10, 12, 10, 12)));
        errorBanner.add(errorLabel, BorderLayout.CENTER);
        errorBanner.setVisible(false);
        JPanel bannerWrap = new JPanel(new BorderLayout());
        bannerWrap.setBackground(Theme.surface());
        bannerWrap.setBorder(new EmptyBorder(12, 24, 0, 24));
        bannerWrap.add(errorBanner);

        JScrollPane scroll = new JScrollPane(form);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.surface());
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        JPanel center = new JPanel(new BorderLayout());
        center.setBackground(Theme.surface());
        center.add(bannerWrap, BorderLayout.NORTH);
        center.add(scroll, BorderLayout.CENTER);

        cancelButton = new AppButton("Cancel", AppButton.Variant.SECONDARY);
        saveButtonLabel = saveLabel;
        saveButton = new AppButton(saveLabel, AppButton.Variant.PRIMARY);
        cancelButton.addActionListener(e -> {
            if (!saving) {
                dispose();
            }
        });
        saveButton.addActionListener(e -> attemptSave());
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(Theme.canvas());
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.border()), new EmptyBorder(14, 24, 14, 24)));
        JLabel legend = new JLabel("<html><font color='" + Theme.hex(Theme.dangerText()) + "'>*</font> Required field</html>");
        legend.setFont(Theme.font(Font.PLAIN, 11));
        legend.setForeground(Theme.muted());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        buttons.add(cancelButton);
        buttons.add(saveButton);
        footer.add(legend, BorderLayout.WEST);
        footer.add(buttons, BorderLayout.EAST);

        root.add(header, BorderLayout.NORTH);
        root.add(center, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);
        setContentPane(root);

        getRootPane().registerKeyboardAction(e -> {
            if (!saving) {
                dispose();
            }
        }, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        // Enter saves from any single-line field; text areas keep Enter for new lines
        getRootPane().setDefaultButton(saveButton);
        this.form = form instanceof FormPanel ? (FormPanel) form : null;

        pack();
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        Dimension size = getSize();
        size.width = Math.min(Math.max(size.width + 20, 640), (int) (screen.width * 0.90));
        size.height = Math.min(size.height + 30, (int) (screen.height * 0.92));
        setSize(size);
        setLocationRelativeTo(owner);
    }

    public void setSaveAction(SaveAction action) {
        this.action = action;
    }

    public void setAsync(boolean async) {
        this.async = async;
    }

    public void showError(String message) {
        // Swing renders HTML px wider than requested, so ask for less than the banner width
        errorLabel.setText(Toast.html(message, Math.max(260, (int) ((getWidth() - 110) * 0.75))));
        errorBanner.setVisible(true);
        errorLabel.getAccessibleContext().setAccessibleName("Error: " + message);
        getContentPane().validate();
        // outline the field the message is about and move focus to it
        if (form != null) {
            form.showFieldError(message);
        }
        getContentPane().repaint();
        Toolkit.getDefaultToolkit().beep();
    }

    /** Name of the field marked invalid by the last failed save, or null. */
    public String getInvalidFieldName() {
        return form == null ? null : form.invalidFieldName();
    }

    public String getErrorText() {
        return errorBanner.isVisible() ? errorLabel.getText() : "";
    }

    private void attemptSave() {
        if (saving) {
            return;
        }
        if (action == null) {
            dispose();
            return;
        }
        if (form != null) {
            form.clearFieldErrors();
        }
        saving = true;
        if (async) {
            saveButton.setText("Saving…");
        }
        com.javarice.gwds.ui.common.UiAsync.run(this, async,
                () -> {
                    action.save();
                    return Boolean.TRUE;
                },
                ok -> {
                    saving = false;
                    saved = true;
                    dispose();
                },
                ex -> {
                    saving = false;
                    saveButton.setText(saveButtonLabel);
                    showError(ex.getMessage());
                },
                ex -> {
                    saving = false;
                    saveButton.setText(saveButtonLabel);
                    java.util.logging.Logger.getLogger(FormDialog.class.getName())
                            .log(java.util.logging.Level.SEVERE, "Save failed in \"" + getTitle() + "\"", ex);
                    showError("Unexpected error (" + ex.getClass().getSimpleName() + ")"
                            + (ex.getMessage() == null ? "" : ": " + ex.getMessage())
                            + ". Details were written to the console.");
                },
                saveButton, cancelButton);
    }

    /** Shows the dialog modally; returns true only if the save action succeeded. */
    public boolean open() {
        setVisible(true);
        return saved;
    }
}
