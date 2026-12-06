package com.javarice.gwds.ui.pages;

import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.MembershipStatus;
import com.javarice.gwds.model.MembershipTier;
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
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;

/**
 * Client Membership page: displays current Membership Status & Tier, interactive tier
 * comparison cards (Standard, Silver, Gold), and the application / tier upgrade form.
 */
public class MembershipPanel extends JPanel implements Refreshable, Theme.Themed {

    private final Services services;
    private final Customer client;
    private final StatusBadge statusBadge = new StatusBadge();
    private final StatusBadge tierBadge = new StatusBadge();
    private final WrapText note = new WrapText("", Theme.font(Font.PLAIN, 13), Theme.muted(), 760);
    private final JComboBox<MembershipTier> tierCombo = Fields.combo(Arrays.asList(MembershipTier.values()));
    private final JTextArea documents = Fields.area("", 3);
    private final PrimaryButton apply = new PrimaryButton("Apply / Update Tier");
    private final WrapText error = new WrapText("", Theme.font(Font.BOLD, 12), Theme.dangerText(), 760);
    private final Map<MembershipTier, Card> tierCards = new EnumMap<>(MembershipTier.class);

    public MembershipPanel(Services services, Customer client) {
        super(new BorderLayout());
        this.services = services;
        this.client = client;
        setOpaque(false);
        setBorder(new EmptyBorder(22, Theme.SPACE_XL, 18, Theme.SPACE_XL));

        JLabel title = new JLabel("Membership & Tiers");
        title.setFont(Theme.display(28));
        title.setForeground(Theme.text());
        JLabel desc = new JLabel("Approved members get product discounts and "
                + Math.round(services.settings.get().getMemberDeliveryDiscountPercent())
                + "% off delivery fees, plus Silver & Gold tier bonuses.");
        desc.setFont(Theme.font(Font.PLAIN, 13));
        desc.setForeground(Theme.muted());
        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        head.add(title);
        head.add(Box.createVerticalStrut(3));
        head.add(desc);

        // ---- tier comparison cards
        JPanel tierRow = new JPanel(new GridLayout(1, 3, Theme.SPACE_MD, 0));
        tierRow.setOpaque(false);
        tierRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (MembershipTier t : MembershipTier.values()) {
            Card tc = buildTierCard(t);
            tierCards.put(t, tc);
            tierRow.add(tc);
        }

        // ---- application / status card
        Card card = new Card(null, 22);
        card.setAccentBar(Theme.brand());
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel statusRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        statusRow.setOpaque(false);
        JLabel s = new JLabel("Your status:");
        s.setFont(Theme.font(Font.BOLD, 14));
        s.setForeground(Theme.text());
        JLabel tl = new JLabel("   Tier:");
        tl.setFont(Theme.font(Font.BOLD, 14));
        tl.setForeground(Theme.text());
        statusBadge.setName("membership.statusBadge");
        tierBadge.setName("membership.tierBadge");
        statusRow.add(s);
        statusRow.add(statusBadge);
        statusRow.add(tl);
        statusRow.add(tierBadge);

        JLabel tierLabel = new JLabel("Select Membership Tier");
        tierLabel.setFont(Theme.font(Font.BOLD, 12));
        tierLabel.setForeground(Theme.text());
        tierCombo.setName("membership.tier");
        tierCombo.setMaximumSize(new Dimension(280, 38));
        tierCombo.addActionListener(e -> highlightSelectedTierCard());

        JLabel docsLabel = new JLabel("Supporting documents");
        docsLabel.setFont(Theme.font(Font.BOLD, 12));
        docsLabel.setForeground(Theme.text());
        docsLabel.setLabelFor(documents);
        documents.setName("membership.documents");
        documents.getAccessibleContext().setAccessibleName("Supporting documents");
        JPanel docsWrap = new JPanel(new BorderLayout());
        docsWrap.setOpaque(false);
        docsWrap.add(Fields.scroll(documents));
        docsWrap.setMaximumSize(new Dimension(760, 88));

        JLabel hint = new JLabel("For example: barangay clearance, DTI permit number, proof of retail operation.");
        hint.setFont(Theme.font(Font.PLAIN, 11));
        hint.setForeground(Theme.muted());
        apply.setName("membership.apply");
        apply.addActionListener(e -> onApply());
        error.setVisible(false);

        for (Component c : new Component[]{statusRow, note, tierLabel, tierCombo, docsLabel, docsWrap, hint, error, apply}) {
            ((javax.swing.JComponent) c).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        card.add(statusRow);
        card.add(Box.createVerticalStrut(10));
        card.add(note);
        card.add(Box.createVerticalStrut(16));
        card.add(tierLabel);
        card.add(Box.createVerticalStrut(6));
        card.add(tierCombo);
        card.add(Box.createVerticalStrut(12));
        card.add(docsLabel);
        card.add(Box.createVerticalStrut(6));
        card.add(docsWrap);
        card.add(Box.createVerticalStrut(4));
        card.add(hint);
        card.add(Box.createVerticalStrut(8));
        card.add(error);
        card.add(Box.createVerticalStrut(8));
        card.add(apply);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(new EmptyBorder(16, 0, 0, 0));
        body.add(tierRow);
        body.add(Box.createVerticalStrut(Theme.SPACE_MD));
        body.add(card);

        JScrollPane sp = new JScrollPane(body);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(18);

        add(head, BorderLayout.NORTH);
        add(sp, BorderLayout.CENTER);
        refresh();
    }

    private Card buildTierCard(MembershipTier t) {
        Card c = new Card(null, 16);
        c.setLayout(new BoxLayout(c, BoxLayout.Y_AXIS));
        c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        JLabel name = new JLabel(t.toString() + " Tier");
        name.setFont(Theme.font(Font.BOLD, 16));
        name.setForeground(Theme.text());
        JLabel perks = new JLabel("<html><body style='width:220px'>" + t.getPerksSummary() + "</body></html>");
        perks.setFont(Theme.font(Font.PLAIN, 12));
        perks.setForeground(Theme.muted());
        JLabel bonus = new JLabel("+" + Math.round(t.getExtraProductDiscountPercent()) + "% product  •  +"
                + Math.round(t.getExtraDeliveryDiscountPercent()) + "% delivery");
        bonus.setFont(Theme.mono(Font.BOLD, 12));
        bonus.setForeground(Theme.brand());
        c.add(name);
        c.add(Box.createVerticalStrut(6));
        c.add(bonus);
        c.add(Box.createVerticalStrut(6));
        c.add(perks);
        c.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (tierCombo.isEnabled()) {
                    tierCombo.setSelectedItem(t);
                    highlightSelectedTierCard();
                }
            }
        });
        return c;
    }

    private void highlightSelectedTierCard() {
        MembershipTier selected = (MembershipTier) tierCombo.getSelectedItem();
        for (Map.Entry<MembershipTier, Card> e : tierCards.entrySet()) {
            MembershipTier t = e.getKey();
            boolean match = t == selected;
            Card c = e.getValue();
            c.setFill(match ? Theme.goldWash() : Theme.surface());
            c.setBorderColor(match ? Theme.ACCENT : Theme.border());
            c.setAccentBar(t == MembershipTier.GOLD ? Theme.CHAMPAGNE
                    : t == MembershipTier.SILVER ? Theme.brand() : match ? Theme.ACCENT : null);
        }
        repaint();
    }

    @Override
    public void refreshTheme() {
        highlightSelectedTierCard();
        note.setForeground(Theme.muted());
        error.setForeground(Theme.dangerText());
    }

    private void onApply() {
        MembershipTier chosen = (MembershipTier) tierCombo.getSelectedItem();
        String docs = documents.getText();
        com.javarice.gwds.ui.common.UiAsync.run(this, services.savesToDatabase(),
                () -> services.customers.applyForMembership(client, chosen, docs),
                updated -> {
                    error.setVisible(false);
                    refresh();
                    Toast.success(this, "Application for " + chosen + " tier sent. An administrator will review it.");
                },
                ex -> {
                    error.setText(ex.getMessage());
                    error.setVisible(true);
                    documents.requestFocusInWindow();
                    revalidate();
                },
                null,
                apply);
    }

    @Override
    public void refresh() {
        MembershipStatus st = client.getMembershipStatus();
        MembershipTier tier = client.getMembershipTier() == null ? MembershipTier.STANDARD : client.getMembershipTier();
        statusBadge.setText(st.toString());
        tierBadge.setText(tier.toString());
        tierCombo.setSelectedItem(tier);
        highlightSelectedTierCard();

        boolean notPending = st != MembershipStatus.PENDING;
        apply.setEnabled(notPending);
        documents.setEnabled(notPending);
        tierCombo.setEnabled(notPending);
        if (st == MembershipStatus.APPROVED) {
            apply.setText("Request Tier Change");
            note.setText("You are an approved " + tier + " member (approved by " + client.getMembershipReviewedBy()
                    + "). Member and tier discounts apply automatically in the Shop. You may request a tier upgrade below.");
        } else if (st == MembershipStatus.PENDING) {
            apply.setText("Pending Review");
            if (client.isPendingUpgrade() && client.getPendingUpgradeTier() != null) {
                note.setText("Your upgrade request to " + client.getPendingUpgradeTier()
                        + " tier is waiting for administrator review. Your current " + tier
                        + " member benefits remain active. Documents sent: " + client.getDisplayMembershipDocuments());
            } else {
                note.setText("Your application for " + tier + " tier is waiting for an administrator to review it. Documents sent: "
                        + client.getDisplayMembershipDocuments());
            }
        } else if (st == MembershipStatus.DENIED) {
            apply.setText("Re-apply for Membership");
            note.setText("Your last application was not approved. Select a tier and apply again with updated documents.");
        } else {
            apply.setText("Apply for Membership");
            note.setText("You are not a member yet. Choose a tier and submit your business documents for administrator review.");
        }
        revalidate();
        repaint();
    }
}
