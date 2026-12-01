package com.javarice.gwds.ui.pages;

import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.MembershipStatus;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.common.Refreshable;
import com.javarice.gwds.ui.components.Card;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.PrimaryButton;
import com.javarice.gwds.ui.components.StatusBadge;
import com.javarice.gwds.ui.components.Toast;
import com.javarice.gwds.ui.components.WrapText;
import com.javarice.gwds.ui.theme.Theme;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;

/**
 * Client: membership status and the application form. Approving or denying stays with the
 * administrator.
 */
public class MembershipPanel extends JPanel implements Refreshable {

    private final Services services;
    private final Customer client;
    private final StatusBadge badge = new StatusBadge();
    private final WrapText note = new WrapText("", Theme.font(Font.PLAIN, 13), Theme.MUTED, 560);
    private final JTextArea documents = Fields.area("", 3);
    private final PrimaryButton apply = new PrimaryButton("Apply for Membership");
    private final WrapText error = new WrapText("", Theme.font(Font.BOLD, 12), Theme.DANGER, 560);

    public MembershipPanel(Services services, Customer client) {
        super(new BorderLayout());
        this.services = services;
        this.client = client;
        setOpaque(false);
        setBorder(new EmptyBorder(22, Theme.SPACE_XL, 18, Theme.SPACE_XL));

        JLabel title = new JLabel("Membership");
        title.setFont(Theme.display(30));
        title.setForeground(Theme.TEXT);
        JLabel desc = new JLabel("Members get a discount on selected products and "
                + Math.round(services.settings.get().getMemberDeliveryDiscountPercent()) + "% off delivery fees.");
        desc.setFont(Theme.font(Font.PLAIN, 13));
        desc.setForeground(Theme.MUTED);
        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        head.add(title);
        head.add(Box.createVerticalStrut(3));
        head.add(desc);

        Card card = new Card(null, 24);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        JPanel statusRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        statusRow.setOpaque(false);
        JLabel s = new JLabel("Your status");
        s.setFont(Theme.font(Font.BOLD, 14));
        s.setForeground(Theme.TEXT);
        statusRow.add(s);
        statusRow.add(badge);
        JLabel docsLabel = new JLabel("Supporting documents");
        docsLabel.setFont(Theme.font(Font.BOLD, 12));
        docsLabel.setForeground(Theme.TEXT);
        docsLabel.setLabelFor(documents);
        documents.setName("membership.documents");
        documents.getAccessibleContext().setAccessibleName("Supporting documents");
        JPanel docsWrap = new JPanel(new BorderLayout());
        docsWrap.setOpaque(false);
        docsWrap.add(Fields.scroll(documents));
        docsWrap.setMaximumSize(new Dimension(560, 96));
        JLabel hint = new JLabel("For example: barangay clearance, DTI permit number, proof of retail operation.");
        hint.setFont(Theme.font(Font.PLAIN, 11));
        hint.setForeground(Theme.MUTED);
        apply.setName("membership.apply");
        apply.addActionListener(e -> onApply());
        error.setVisible(false);
        for (Component c : new Component[]{statusRow, note, docsLabel, docsWrap, hint, error, apply}) {
            ((javax.swing.JComponent) c).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        card.add(statusRow);
        card.add(Box.createVerticalStrut(12));
        card.add(note);
        card.add(Box.createVerticalStrut(18));
        card.add(docsLabel);
        card.add(Box.createVerticalStrut(6));
        card.add(docsWrap);
        card.add(Box.createVerticalStrut(4));
        card.add(hint);
        card.add(Box.createVerticalStrut(8));
        card.add(error);
        card.add(Box.createVerticalStrut(8));
        card.add(apply);

        JPanel holder = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        holder.setOpaque(false);
        card.setPreferredSize(new Dimension(640, card.getPreferredSize().height + 20));
        holder.add(card);
        add(head, BorderLayout.NORTH);
        JPanel center = new JPanel(new BorderLayout());
        center.setOpaque(false);
        center.setBorder(new EmptyBorder(18, 0, 0, 0));
        center.add(holder, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        refresh();
    }

    private void onApply() {
        try {
            services.customers.applyForMembership(client, documents.getText());
            error.setVisible(false);
            refresh();
            Toast.success(this, "Application sent. An administrator will review it.");
        } catch (ValidationException ex) {
            error.setText(ex.getMessage());
            error.setVisible(true);
            documents.requestFocusInWindow();
            revalidate();
        }
    }

    @Override
    public void refresh() {
        MembershipStatus st = client.getMembershipStatus();
        badge.setText(st.toString());
        boolean canApply = st == MembershipStatus.NONE || st == MembershipStatus.DENIED;
        apply.setEnabled(canApply);
        documents.setEnabled(canApply);
        if (st == MembershipStatus.APPROVED) {
            note.setText("You are a member. Approved by " + client.getMembershipReviewedBy()
                    + ". Member prices already show in the Shop.");
        } else if (st == MembershipStatus.PENDING) {
            note.setText("Your application is waiting for an administrator to review it. Documents sent: "
                    + client.getMembershipDocuments());
        } else if (st == MembershipStatus.DENIED) {
            note.setText("Your last application was not approved. You can apply again with updated documents.");
        } else {
            note.setText("You are not a member yet. Apply with your business documents; an administrator reviews each application.");
        }
        revalidate();
        repaint();
    }

    /** Text of the status badge (used by the automated UI test). */
    public String statusText() {
        return client.getMembershipStatus().toString();
    }
}
