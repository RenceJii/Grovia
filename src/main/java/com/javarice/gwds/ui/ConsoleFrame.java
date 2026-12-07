package com.javarice.gwds.ui;

import com.javarice.gwds.model.User;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.common.Refreshable;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.Glyphs;
import com.javarice.gwds.ui.components.ProductImages;
import com.javarice.gwds.ui.components.ThemeToggleButton;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.ui.theme.ThemePalette;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicButtonUI;

/**
 * Shared console window for every role: a navy icon rail, a top bar with the signed-in user and
 * Sign out, and a CardLayout of pages. Each role's console (administrator, client, supplier,
 * rider) is a subclass that only says which pages it has, so a role never gets a page it may not
 * use. The services still enforce the permissions behind each page.
 */
public abstract class ConsoleFrame extends JFrame implements Theme.Themed {

    /** One rail entry and the page it opens. */
    public static final class Page {
        final String key;
        final String label;
        final String title;
        final String glyph;
        final boolean groupStart;
        final JComponent view;

        /**
         * @param label      short rail label
         * @param title      page title for the breadcrumb and tooltip
         * @param glyph      icon name (see Glyphs)
         * @param groupStart draw a divider above this entry
         */
        public Page(String key, String label, String title, String glyph, boolean groupStart, JComponent view) {
            this.key = key;
            this.label = label;
            this.title = title;
            this.glyph = glyph;
            this.groupStart = groupStart;
            this.view = view;
        }
    }

    protected final Services services;
    protected final User user;
    private final List<Page> pageList = new java.util.ArrayList<>();
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final FadeLayerUI fade = new FadeLayerUI();
    private final Map<String, JComponent> pages = new LinkedHashMap<>();
    private final Map<String, RailItem> nav = new LinkedHashMap<>();
    private final Map<String, String> titles = new LinkedHashMap<>();
    private final JLabel breadcrumb = new JLabel();
    private final JLabel contextMeta = new JLabel();
    private final ThemeToggleButton themeToggle = new ThemeToggleButton();
    private final AppButton syncBtn = new AppButton("Sync", AppButton.Variant.SECONDARY).compact();
    private AppButton mysqlLiveBtn;
    private final AppButton signOut = new AppButton("Sign out", AppButton.Variant.SECONDARY);
    private Chip demoChip;
    private Runnable onSignOut;
    private String current;
    private long lastFocusSyncMs;
    private boolean initialized;

    /**
     * @param user the signed-in user shown in the top bar (may be null for the admin console in tests)
     */
    protected ConsoleFrame(String windowTitle, Services services, User user) {
        super(windowTitle);
        this.services = services;
        this.user = user;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setIconImages(com.javarice.gwds.ui.components.Brand.windowIcons());
        setMinimumSize(new Dimension(1180, 720));
        setSize(1400, 860);
        setLocationRelativeTo(null);
        setExtendedState(MAXIMIZED_BOTH);

        content.setOpaque(false);
        // subclasses build their pages from services, user and showPage only (fields of their own are not set yet)
        for (Page p : createPages()) {
            pageList.add(p);
            register(p.key, p.title, p.view);
        }

        JPanel root = new JPanel(new BorderLayout());
        root.add(buildRail(), BorderLayout.WEST);
        JPanel main = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Theme.paintCanvas((Graphics2D) g, getWidth(), getHeight());
            }
        };
        main.add(buildTopBar(), BorderLayout.NORTH);
        main.add(new javax.swing.JLayer<>(content, fade), BorderLayout.CENTER);
        root.add(main, BorderLayout.CENTER);
        setContentPane(root);
        com.javarice.gwds.ui.components.FullScreen.install(this);
        getRootPane().registerKeyboardAction(e -> refreshCurrentPage(true),
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F5, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        getRootPane().registerKeyboardAction(e -> openCommandPalette(),
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_K, java.awt.event.InputEvent.CTRL_DOWN_MASK),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        if (hasLiveDatabase()) {
            getRootPane().registerKeyboardAction(e -> openLiveDatabase(),
                    javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_D,
                            java.awt.event.InputEvent.CTRL_DOWN_MASK | java.awt.event.InputEvent.SHIFT_DOWN_MASK),
                    JComponent.WHEN_IN_FOCUSED_WINDOW);
        }
        content.setFocusable(true);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                content.requestFocusInWindow();
            }
        });
        addWindowFocusListener(new java.awt.event.WindowFocusListener() {
            @Override
            public void windowGainedFocus(java.awt.event.WindowEvent e) {
                if (services.savesToDatabase()) {
                    long now = System.currentTimeMillis();
                    if (now - lastFocusSyncMs >= 2000L) {
                        lastFocusSyncMs = now;
                        refreshCurrentPage(false);
                    }
                }
            }

            @Override
            public void windowLostFocus(java.awt.event.WindowEvent e) {
            }
        });
        ProductImages.warmAsync(services.products.findAll().stream().map(com.javarice.gwds.model.Product::getName).toList());
        showPage(pageList.get(0).key);
        initialized = true;
    }

    @Override
    public void dispose() {
        fade.stop();
        for (RailItem item : nav.values()) {
            item.stopAnimation();
        }
        super.dispose();
    }

    /** The pages of this role's console, in rail order; the first one opens on start. */
    protected abstract List<Page> createPages();

    /** Text of the user chip in the top bar, for example "Ben Tumulak, Rider". */
    protected String userLabel() {
        return user == null ? "Signed out" : user.getFullName() + ", " + user.getRole();
    }

    /** What "Sign out" does (App returns to the login screen). Without one the button is hidden. */
    public void setOnSignOut(Runnable onSignOut) {
        this.onSignOut = onSignOut;
        signOut.setVisible(onSignOut != null);
    }

    private boolean hasLiveDatabase() {
        return services.savesToDatabase() && services.database() != null;
    }

    private void openLiveDatabase() {
        com.javarice.gwds.ui.components.LiveDatabaseDialog.open(this, services.database());
    }

    private void register(String key, String title, JComponent page) {
        pages.put(key, page);
        titles.put(key, title);
        page.setOpaque(false);
        content.add(page, key);
    }

    /** Shows a page and reloads it from the in-memory collections. */
    public final void showPage(String key) {
        JComponent page = pages.get(key);
        if (page == null) {
            return;
        }
        com.javarice.gwds.ui.components.Toast.dismissAll(this);
        if (page instanceof Refreshable) {
            ((Refreshable) page).refresh();
            if (services.savesToDatabase()) {
                com.javarice.gwds.ui.common.UiAsync.syncAndRefresh(services, () -> {
                    if (isDisplayable() && key.equals(current)) {
                        ((Refreshable) page).refresh();
                        refreshBadges();
                    }
                });
            }
        }
        cards.show(content, key);
        if (initialized && !key.equals(current)) {
            fade.play();
        }
        current = key;
        for (Map.Entry<String, RailItem> e : nav.entrySet()) {
            e.getValue().setSelected(e.getKey().equals(key));
        }
        updateBreadcrumb();
        refreshBadges();
    }

    /** Deep-link navigation: switches to a page, optionally selects a filter preset and highlights a record ID. */
    public final void openPage(String key, String filterPreset, Integer recordId) {
        showPage(key);
        JComponent page = pages.get(key);
        if (page instanceof com.javarice.gwds.ui.common.CrudPanel<?> cp) {
            cp.applyPresetAndSelect(filterPreset, recordId);
        }
    }

    /** Refreshes the currently visible page (syncing from MySQL first when database-backed). */
    public final void refreshCurrentPage(boolean showToast) {
        if (current == null) {
            return;
        }
        JComponent page = pages.get(current);
        if (services.savesToDatabase()) {
            com.javarice.gwds.ui.common.UiAsync.syncAndRefresh(services, ok -> {
                if (isDisplayable()) {
                    if (page instanceof Refreshable r) {
                        r.refresh();
                    }
                    refreshBadges();
                    if (showToast) {
                        if (ok) {
                            com.javarice.gwds.ui.components.Toast.success(this, "Synced latest records from MySQL.");
                        } else {
                            com.javarice.gwds.ui.components.Toast.error(this, "Could not sync from MySQL; showing cached data.");
                        }
                    }
                }
            });
        } else {
            if (page instanceof Refreshable r) {
                r.refresh();
            }
            refreshBadges();
            if (showToast) {
                com.javarice.gwds.ui.components.Toast.info(this, "View refreshed.");
            }
        }
    }

    /** Optional per-page live badge counts (unread messages, pending queues, alerts) shown on the rail. */
    protected Map<String, Integer> railBadges() {
        return java.util.Collections.emptyMap();
    }

    /** Updates numeric badge pills across all rail items. */
    public final void refreshBadges() {
        Map<String, Integer> counts = railBadges();
        for (Map.Entry<String, RailItem> e : nav.entrySet()) {
            e.getValue().setBadgeCount(counts.getOrDefault(e.getKey(), 0));
        }
    }

    private void updateBreadcrumb() {
        if (current == null) {
            return;
        }
        breadcrumb.setText("<html><font color='" + Theme.hex(Theme.muted()) + "'>Grovia</font>&nbsp;&nbsp;<font color='"
                + Theme.hex(Theme.CHAMPAGNE) + "'>&bull;</font>&nbsp;&nbsp;<font color='" + Theme.hex(Theme.text())
                + "'><b>" + titles.get(current).replace("&", "&amp;") + "</b></font></html>");
    }

    @Override
    public void refreshTheme() {
        updateBreadcrumb();
        contextMeta.setForeground(Theme.muted());
        syncBtn.setIcon(Glyphs.of("refresh", Theme.text(), 13));
        if (mysqlLiveBtn != null) {
            mysqlLiveBtn.setIcon(Glyphs.of("dashboard", Theme.successText(), 13));
        }
        signOut.setIcon(Glyphs.of("logout", Theme.text(), 14));
        if (demoChip != null) {
            demoChip.setIcon(Glyphs.of("alert", Theme.warningText(), 14));
        }
    }

    public JComponent page(String key) {
        return pages.get(key);
    }

    // ---------------------------------------------------------------- top bar

    private JComponent buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                boolean dark = Theme.isDark();
                g2.setColor(ThemePalette.withAlpha(Theme.topBar(), dark ? 228 : 238));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(dark ? ThemePalette.HAIRLINE_DARK : Theme.border());
                g2.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
                g2.dispose();
            }
        };
        bar.setOpaque(false);
        bar.setBorder(new EmptyBorder(10, Theme.SPACE_LG, 10, Theme.SPACE_LG));
        breadcrumb.setFont(Theme.font(Font.PLAIN, 13));
        breadcrumb.setForeground(Theme.text());
        contextMeta.setText("  |   Cebu City  ·  " + LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d")));
        contextMeta.setFont(Theme.font(Font.PLAIN, 12));
        contextMeta.setForeground(Theme.muted());
        Box left = Box.createHorizontalBox();
        left.add(breadcrumb);
        left.add(contextMeta);
        bar.add(left, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        right.setOpaque(false);

        Chip searchChip = new Chip(Glyphs.of("search", Theme.muted(), 13), "Quick jump  Ctrl+K", null);
        searchChip.setName("app.search");
        searchChip.placeholder = true;
        searchChip.setToolTipText("Search pages, orders, products, or suppliers (Ctrl+K)");
        searchChip.getAccessibleContext().setAccessibleName("Quick command palette");
        searchChip.addActionListener(e -> openCommandPalette());
        right.add(searchChip);

        syncBtn.setName("app.sync");
        syncBtn.setIcon(Glyphs.of("refresh", Theme.text(), 13));
        syncBtn.setRequestFocusEnabled(false);
        syncBtn.setToolTipText("Refresh & sync latest data (F5)");
        syncBtn.addActionListener(e -> refreshCurrentPage(true));
        right.add(syncBtn);

        if (hasLiveDatabase()) {
            mysqlLiveBtn = new AppButton("MySQL Live", AppButton.Variant.SECONDARY).compact();
            mysqlLiveBtn.setName("app.mysqlLive");
            mysqlLiveBtn.setIcon(Glyphs.of("dashboard", Theme.successText(), 13));
            mysqlLiveBtn.setRequestFocusEnabled(false);
            mysqlLiveBtn.setToolTipText("Inspect live MySQL tables or open phpMyAdmin (Ctrl+Shift+D)");
            mysqlLiveBtn.addActionListener(e -> openLiveDatabase());
            right.add(mysqlLiveBtn);
        } else {
            demoChip = new Chip(Glyphs.of("alert", Theme.warningText(), 13), "Demo mode", null);
            demoChip.setName("app.demo-mode");
            demoChip.setFocusable(false);
            demoChip.setRolloverEnabled(false);
            demoChip.setToolTipText("MySQL was not available. Changes are kept in memory and lost when Grovia closes.");
            right.add(demoChip);
        }

        JComponent divider = new JComponent() {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(1, 20);
            }

            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Theme.border());
                g.fillRect(0, 2, 1, getHeight() - 4);
            }
        };
        right.add(divider);

        String label = userLabel();
        String shortName = label.contains(",") ? label.substring(0, label.indexOf(',')).trim() : label;
        String displayChip = shortName.length() > 18 ? shortName.substring(0, 17) + "…" : shortName;
        Chip userChip = new Chip(null, displayChip, com.javarice.gwds.ui.components.Logos.initials(shortName));
        userChip.setFocusable(false);
        userChip.setRolloverEnabled(false);
        userChip.setToolTipText(label);
        right.add(userChip);

        themeToggle.setName("app.themeToggle");
        right.add(themeToggle);

        signOut.compact();
        signOut.setRequestFocusEnabled(false);
        signOut.setIcon(Glyphs.of("logout", Theme.text(), 14));
        signOut.setName("app.signout");
        signOut.setVisible(false);
        signOut.addActionListener(e -> {
            if (onSignOut != null) {
                onSignOut.run();
            }
        });
        right.add(signOut);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    // ---------------------------------------------------------------- Ctrl+K command palette

    /** One command palette entry: primary text, subtle category tag, and action when chosen. */
    protected record PaletteEntry(String label, String kind, Runnable action) {
    }

    /** Role-specific records offered in the Quick Command Palette beyond page navigation. */
    protected List<PaletteEntry> paletteRecords() {
        return List.of();
    }

    /** Opens the Quick Command Palette: filter pages & live records by keyword, Enter to jump, Esc to close. */
    public final void openCommandPalette() {
        List<PaletteEntry> all = new java.util.ArrayList<>();
        for (Page p : pageList) {
            all.add(new PaletteEntry(p.title, "Page", () -> showPage(p.key)));
        }
        all.addAll(paletteRecords());

        javax.swing.JDialog dlg = new javax.swing.JDialog(this);
        dlg.setUndecorated(true);
        dlg.setBackground(ThemePalette.withAlpha(Theme.canvas(), 0));
        com.javarice.gwds.ui.components.RoundedPanel panel = new com.javarice.gwds.ui.components.RoundedPanel(
                new BorderLayout(0, 8), Theme.surface(), Theme.border(), Theme.ARC_CARD, 14) {
            @Override
            protected boolean glassEffect() {
                return true;
            }
        };
        panel.setAccentBar(Theme.CHAMPAGNE);

        javax.swing.JTextField field = new javax.swing.JTextField() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getText().isEmpty()) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g2.setFont(getFont());
                    g2.setColor(Theme.placeholder());
                    FontMetrics fm = g2.getFontMetrics();
                    java.awt.Insets in = getInsets();
                    g2.drawString("Search pages, orders, products, or suppliers…", in.left,
                            in.top + (getHeight() - in.top - in.bottom - fm.getHeight()) / 2 + fm.getAscent());
                    g2.dispose();
                }
            }
        };
        field.setUI(new javax.swing.plaf.basic.BasicTextFieldUI());
        field.setName("app.palette.query");
        field.setOpaque(false);
        field.setFont(Theme.font(Font.PLAIN, 15));
        field.setForeground(Theme.text());
        field.setCaretColor(Theme.text());
        field.setSelectionColor(Theme.accentTint());
        field.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.hairline()),
                new EmptyBorder(6, 10, 10, 10)));
        field.getAccessibleContext().setAccessibleName("Quick command search");

        javax.swing.DefaultListModel<PaletteEntry> model = new javax.swing.DefaultListModel<>();
        javax.swing.JList<PaletteEntry> list = new javax.swing.JList<>(model);
        list.setUI(new javax.swing.plaf.basic.BasicListUI());
        list.setOpaque(false);
        list.setFocusable(false);
        list.setCellRenderer((l, entry, index, selected, focused) -> {
            JPanel row = new JPanel(new BorderLayout(12, 0)) {
                @Override
                protected void paintComponent(Graphics g) {
                    if (selected) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g2.setColor(Theme.selectedRow());
                        g2.fillRoundRect(0, 1, getWidth() - 1, getHeight() - 2, 10, 10);
                        g2.setColor(ThemePalette.withAlpha(Theme.CHAMPAGNE, Theme.isDark() ? 90 : 120));
                        g2.drawRoundRect(0, 1, getWidth() - 1, getHeight() - 2, 10, 10);
                        g2.dispose();
                    }
                }
            };
            row.setOpaque(false);
            row.setBorder(new EmptyBorder(8, 12, 8, 12));
            JLabel text = new JLabel(entry.label());
            text.setFont(Theme.font(selected ? Font.BOLD : Font.PLAIN, 13));
            text.setForeground(Theme.text());
            JLabel kind = new JLabel(entry.kind());
            kind.setFont(Theme.font(Font.BOLD, 11));
            kind.setForeground(selected ? Theme.brand() : Theme.muted());
            row.add(text, BorderLayout.CENTER);
            row.add(kind, BorderLayout.EAST);
            return row;
        });

        javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(list);
        Theme.stripScrollPaneChrome(scroll);
        scroll.setHorizontalScrollBarPolicy(javax.swing.JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setPreferredSize(new Dimension(540, 310));

        JLabel emptyHint = new JLabel("No matching pages or records.", javax.swing.SwingConstants.CENTER);
        emptyHint.setFont(Theme.font(Font.PLAIN, 13));
        emptyHint.setForeground(Theme.muted());
        CardLayout bodyCards = new CardLayout();
        JPanel body = new JPanel(bodyCards);
        body.setOpaque(false);
        body.add(scroll, "list");
        body.add(emptyHint, "empty");

        Runnable filter = () -> {
            String q = field.getText().trim().toLowerCase(java.util.Locale.ROOT);
            model.clear();
            all.stream()
                    .filter(e -> q.isEmpty() || (e.label() + " " + e.kind()).toLowerCase(java.util.Locale.ROOT).contains(q))
                    .limit(50)
                    .forEach(model::addElement);
            bodyCards.show(body, model.isEmpty() ? "empty" : "list");
            if (!model.isEmpty()) {
                list.setSelectedIndex(0);
            }
        };
        Runnable runSelected = () -> {
            PaletteEntry chosen = list.getSelectedValue();
            dlg.dispose();
            if (chosen != null) {
                chosen.action().run();
            }
        };
        field.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                filter.run();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                filter.run();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                filter.run();
            }
        });
        field.addActionListener(e -> runSelected.run());
        bindKey(field, "DOWN", () -> moveSelection(list, 1));
        bindKey(field, "UP", () -> moveSelection(list, -1));
        bindKey(field, "ESCAPE", dlg::dispose);
        list.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                int i = list.locationToIndex(e.getPoint());
                if (i >= 0) {
                    list.setSelectedIndex(i);
                    runSelected.run();
                }
            }
        });
        dlg.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowDeactivated(java.awt.event.WindowEvent e) {
                dlg.dispose();
            }
        });

        JLabel footerHint = new JLabel("Up / Down Navigate   ·   Enter Open   ·   Esc Close");
        footerHint.setFont(Theme.font(Font.PLAIN, 11));
        footerHint.setForeground(Theme.muted());
        footerHint.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.hairline()), new EmptyBorder(8, 10, 2, 10)));

        panel.add(field, BorderLayout.NORTH);
        panel.add(body, BorderLayout.CENTER);
        panel.add(footerHint, BorderLayout.SOUTH);
        dlg.setContentPane(panel);
        filter.run();
        dlg.pack();
        dlg.setLocation(getX() + (getWidth() - dlg.getWidth()) / 2, getY() + 84);
        dlg.setVisible(true);
        field.requestFocusInWindow();
    }

    private static void bindKey(JComponent c, String key, Runnable action) {
        c.getInputMap(JComponent.WHEN_FOCUSED).put(javax.swing.KeyStroke.getKeyStroke(key), key);
        c.getActionMap().put(key, new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                action.run();
            }
        });
    }

    private static void moveSelection(javax.swing.JList<?> list, int delta) {
        int n = list.getModel().getSize();
        if (n == 0) {
            return;
        }
        int i = Math.floorMod(list.getSelectedIndex() + delta, n);
        list.setSelectedIndex(i);
        list.ensureIndexIsVisible(i);
    }

    /** White/dark rounded interactive pill or status badge with an optional icon or avatar initials. */
    static final class Chip extends JButton {
        private final String avatar;
        boolean placeholder;

        Chip(Icon icon, String text, String avatar) {
            super(text, icon);
            this.avatar = avatar;
            setUI(new BasicButtonUI());
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setRequestFocusEnabled(false);
            setFont(Theme.font(Font.PLAIN, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(getFont());
            int lead = avatar != null ? 30 : getIcon() != null ? 22 : 0;
            return new Dimension(fm.stringWidth(getText()) + lead + 26, 34);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int h = getHeight() - 2;
            boolean hot = isRolloverEnabled() && getModel().isRollover();
            g2.setColor(hot ? Theme.rowHover()
                    : ThemePalette.withAlpha(Theme.isDark() ? ThemePalette.DARK_SURFACE_ELEVATED : ThemePalette.WHITE,
                            Theme.isDark() ? 220 : 240));
            g2.fillRoundRect(0, 1, getWidth() - 1, h - 1, h, h);
            g2.setColor(isFocusOwner() ? Theme.focus() : hot ? Theme.borderHover() : Theme.border());
            g2.setStroke(new BasicStroke(isFocusOwner() ? 1.5f : 1.0f));
            g2.drawRoundRect(0, 1, getWidth() - 1, h - 1, h, h);
            int x = 13;
            if (avatar != null) {
                x = 5;
                int d = h - 9;
                g2.setPaint(new GradientPaint(x, 5, Theme.MIDNIGHT, x + d, 5 + d, Theme.BRAND));
                g2.fillOval(x, 5, d, d);
                g2.setColor(Theme.CHAMPAGNE);
                g2.setFont(Theme.font(Font.BOLD, 11));
                FontMetrics afm = g2.getFontMetrics();
                g2.drawString(avatar, x + (d - afm.stringWidth(avatar)) / 2, 5 + (d - afm.getHeight()) / 2 + afm.getAscent());
                x += d + 9;
            } else if (getIcon() != null) {
                getIcon().paintIcon(this, g2, x, (getHeight() - getIcon().getIconHeight()) / 2);
                x += getIcon().getIconWidth() + 8;
            }
            g2.setFont(getFont());
            g2.setColor(placeholder ? Theme.placeholder() : Theme.text());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(getText(), x, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    // ---------------------------------------------------------------- icon rail

    private JComponent buildRail() {
        JPanel rail = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();
                g2.setPaint(new GradientPaint(0f, 0f, new Color(0x040812), w, h, Theme.SAPPHIRE));
                g2.fillRect(0, 0, w, h);
                g2.setPaint(new RadialGradientPaint(w / 2f, 44f, 68f, new float[]{0f, 1f},
                        new Color[]{new Color(229, 169, 59, 38), new Color(229, 169, 59, 0)}));
                g2.fillOval(w / 2 - 68, 44 - 68, 136, 136);
                g2.setColor(new Color(229, 169, 59, 52));
                g2.drawLine(w - 1, 0, w - 1, h);
                g2.dispose();
            }
        };
        rail.setLayout(new BorderLayout(0, 8));
        rail.setPreferredSize(new Dimension(92, 100));
        rail.setBorder(new EmptyBorder(14, 10, 10, 10));

        JComponent logo = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                java.awt.image.BufferedImage icon = com.javarice.gwds.ui.components.Brand.emblem(44);
                int x = (getWidth() - 44) / 2;
                if (icon != null) {
                    g2.drawImage(icon, x, 0, null);
                } else {
                    // fallback if the logo file is missing
                    g2.setColor(Color.BLACK);
                    g2.fillRoundRect(x, 0, 48, 48, 14, 14);
                    g2.setColor(Theme.ACCENT);
                    g2.setFont(Theme.font(Font.BOLD, 22));
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString("G", x + 24 - fm.stringWidth("G") / 2, 24 + fm.getAscent() / 2 - 3);
                }
                g2.dispose();
            }
        };
        logo.setToolTipText("Grovia grocery wholesale, Cebu City");
        Dimension ld = new Dimension(72, 48);
        logo.setPreferredSize(ld);
        logo.setMaximumSize(ld);
        logo.setAlignmentX(Component.CENTER_ALIGNMENT);
        rail.add(logo, BorderLayout.NORTH);

        JPanel items = new JPanel();
        items.setOpaque(false);
        items.setLayout(new BoxLayout(items, BoxLayout.Y_AXIS));
        for (Page p : pageList) {
            if (p.groupStart) {
                divider(items);
            }
            item(items, p.key, p.label, p.title, p.glyph);
        }
        items.add(Box.createVerticalGlue());

        javax.swing.JScrollPane railScroll = new javax.swing.JScrollPane(items);
        Theme.stripScrollPaneChrome(railScroll);
        railScroll.setHorizontalScrollBarPolicy(javax.swing.JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        railScroll.setVerticalScrollBarPolicy(javax.swing.JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        railScroll.getVerticalScrollBar().setPreferredSize(new Dimension(0, 0));
        railScroll.getVerticalScrollBar().setUnitIncrement(24);
        rail.add(railScroll, BorderLayout.CENTER);
        return rail;
    }

    private void divider(JPanel rail) {
        JComponent d = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(com.javarice.gwds.ui.theme.ThemePalette.HAIRLINE_DARK);
                g.fillRect(16, getHeight() / 2, getWidth() - 32, 1);
            }
        };
        Dimension dd = new Dimension(72, 12);
        d.setPreferredSize(dd);
        d.setMaximumSize(dd);
        d.setAlignmentX(Component.CENTER_ALIGNMENT);
        rail.add(d);
    }

    private void item(JPanel rail, String key, String shortLabel, String title, String glyph) {
        RailItem n = new RailItem(shortLabel, glyph, title);
        n.setName("nav." + key);
        n.addActionListener(e -> showPage(key));
        nav.put(key, n);
        rail.add(n);
        rail.add(Box.createVerticalStrut(2));
    }

    /** Fades a newly shown page in smoothly over 140 ms using elapsed wall-clock time. */
    static final class FadeLayerUI extends javax.swing.plaf.LayerUI<JComponent> {
        private float alpha;
        private long startMs;
        private JComponent layer;
        private final javax.swing.Timer timer = new javax.swing.Timer(15, e -> step());

        @Override
        public void installUI(JComponent c) {
            super.installUI(c);
            layer = c;
        }

        void play() {
            alpha = 1f;
            startMs = System.currentTimeMillis();
            timer.restart();
        }

        void stop() {
            timer.stop();
        }

        private void step() {
            float elapsed = (System.currentTimeMillis() - startMs) / 140f;
            alpha = Math.max(0f, 1f - elapsed);
            if (alpha <= 0f) {
                alpha = 0f;
                timer.stop();
            }
            if (layer != null) {
                layer.repaint();
            }
        }

        @Override
        public void paint(Graphics g, JComponent c) {
            super.paint(g, c);
            if (alpha > 0) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(ThemePalette.withAlpha(Theme.canvas(), Math.round(alpha * 150)));
                g2.fillRect(0, 0, c.getWidth(), c.getHeight());
                g2.dispose();
            }
        }
    }

    /** Rail button: icon above a short label; active page sits on a Grovia-gold tile, with optional badge pill. */
    static final class RailItem extends JButton {
        private final String glyph;
        private float hover;
        private int badgeCount;
        private final javax.swing.Timer fade = new javax.swing.Timer(15, null);

        RailItem(String text, String glyph, String title) {
            super(text);
            this.glyph = glyph;
            setToolTipText(title);
            getAccessibleContext().setAccessibleName(title);
            setUI(new BasicButtonUI());
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setRequestFocusEnabled(false); // mouse clicks do not leave a focus ring; Tab still reaches it
            setFont(Theme.font(Font.PLAIN, 11));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setAlignmentX(Component.CENTER_ALIGNMENT);
            Dimension d = new Dimension(72, 44);
            setPreferredSize(d);
            setMaximumSize(d);
            setMinimumSize(d);
            fade.addActionListener(e -> {
                float target = getModel().isRollover() ? 1f : 0f;
                hover += (target - hover) * 0.3f;
                if (Math.abs(target - hover) < 0.02f) {
                    hover = target;
                    fade.stop();
                }
                repaint();
            });
            getModel().addChangeListener(e -> fade.start());
            addFocusListener(new java.awt.event.FocusAdapter() {
                @Override
                public void focusGained(java.awt.event.FocusEvent e) {
                    repaint();
                }

                @Override
                public void focusLost(java.awt.event.FocusEvent e) {
                    repaint();
                }
            });
        }

        @Override
        public void setSelected(boolean b) {
            super.setSelected(b);
            repaint();
        }

        void setBadgeCount(int count) {
            int next = Math.max(0, count);
            if (this.badgeCount != next) {
                this.badgeCount = next;
                repaint();
            }
        }

        void stopAnimation() {
            fade.stop();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            boolean sel = isSelected();
            if (sel) {
                g2.setColor(new Color(245, 158, 11, 32));
                g2.fillRoundRect(0, 0, w, h, Theme.ARC_NAV + 4, Theme.ARC_NAV + 4);
                g2.setPaint(new GradientPaint(0f, 0f, ThemePalette.GOLD_TOP_HOVER, 0f, h, ThemePalette.YELLOW_HOVER));
                g2.fillRoundRect(3, 1, w - 6, h - 2, Theme.ARC_NAV, Theme.ARC_NAV);
                g2.setColor(new Color(255, 255, 255, 90));
                g2.drawLine(Theme.ARC_NAV / 2 + 2, 2, w - Theme.ARC_NAV / 2 - 2, 2);
            } else if (hover > 0) {
                g2.setColor(new Color(255, 255, 255, Math.round(hover * 26)));
                g2.fillRoundRect(3, 1, w - 6, h - 2, Theme.ARC_NAV, Theme.ARC_NAV);
            }
            if (isFocusOwner()) {
                g2.setColor(sel ? Theme.BRAND_DARK : Theme.CHAMPAGNE);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawRoundRect(4, 2, w - 9, h - 5, Theme.ARC_NAV - 4, Theme.ARC_NAV - 4);
            }
            Color fg = sel ? ThemePalette.INK : hover > 0.45f ? Color.WHITE : Theme.SIDEBAR_TEXT;
            Icon icon = Glyphs.of(glyph, fg, 19);
            icon.paintIcon(this, g2, (w - 19) / 2, 5);
            g2.setFont(Theme.font(sel ? Font.BOLD : Font.PLAIN, 11));
            g2.setColor(fg);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(getText(), (w - fm.stringWidth(getText())) / 2, 36);
            if (badgeCount > 0) {
                String txt = badgeCount > 99 ? "99+" : String.valueOf(badgeCount);
                g2.setFont(Theme.mono(Font.BOLD, 10));
                FontMetrics bfm = g2.getFontMetrics();
                int bw = Math.max(16, bfm.stringWidth(txt) + 8);
                int bh = 15;
                int bx = w - bw - 4;
                int by = 2;
                g2.setColor(Theme.MIDNIGHT);
                g2.fillRoundRect(bx - 1, by - 1, bw + 2, bh + 2, bh + 2, bh + 2);
                g2.setColor(sel ? ThemePalette.INK : ThemePalette.DANGER);
                g2.fillRoundRect(bx, by, bw, bh, bh, bh);
                g2.setColor(Color.WHITE);
                g2.drawString(txt, bx + (bw - bfm.stringWidth(txt)) / 2, by + (bh - bfm.getHeight()) / 2 + bfm.getAscent());
            }
            g2.dispose();
        }
    }
}
