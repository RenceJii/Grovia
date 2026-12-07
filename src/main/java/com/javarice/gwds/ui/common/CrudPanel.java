package com.javarice.gwds.ui.common;

import com.javarice.gwds.controller.ExtraAction;
import com.javarice.gwds.controller.ModuleController;
import com.javarice.gwds.controller.RecordDetails;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.Card;
import com.javarice.gwds.ui.components.Dialogs;
import com.javarice.gwds.ui.components.Responsive;
import com.javarice.gwds.ui.components.SearchField;
import com.javarice.gwds.ui.components.Toast;
import com.javarice.gwds.ui.table.FitTable;
import com.javarice.gwds.ui.table.RecordTableModel;
import com.javarice.gwds.ui.table.TableStyler;
import com.javarice.gwds.ui.theme.Theme;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.TableRowSorter;

/**
 * Generic management screen used by every C.R.U.D. module: title and description,
 * search and filter controls, Add / View / Edit / Delete buttons, a JTable bound to the
 * in-memory collection, an empty state and a live details panel.
 */
public class CrudPanel<T> extends JPanel implements Refreshable, Theme.Themed {

    private final ModuleController<T> controller;
    private final RecordTableModel<T> model;
    private final JTable table;
    private final TableRowSorter<RecordTableModel<T>> sorter;
    private final SearchField search;
    private final JComboBox<String> filter;
    private final AppButton addButton;
    private final AppButton viewButton;
    private final AppButton editButton;
    private final AppButton deleteButton;
    private final List<AppButton> extraButtons = new ArrayList<>();
    private final List<ExtraAction<T>> extras;
    private final CardLayout cards = new CardLayout();
    private final JPanel tableHolder = new JPanel(cards);
    private final EmptyState emptyNoData;
    private final EmptyState emptyNoMatch;
    private final DetailsView details = new DetailsView(205);
    private final JLabel countLabel = new JLabel();
    private final JScrollPane tableScroll;
    private final JScrollPane detailsScroll;
    private String visibleCard = "table";

    public CrudPanel(ModuleController<T> controller) {
        this.controller = controller;
        this.extras = controller.extraActions();
        setLayout(new BorderLayout(0, 16));
        setOpaque(false);
        setBorder(new EmptyBorder(22, Theme.SPACE_XL, 18, Theme.SPACE_XL));

        // ---------- header
        JPanel header = new JPanel(new BorderLayout(Theme.SPACE_MD, 0));
        header.setOpaque(false);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = new JLabel(controller.title());
        title.setFont(Theme.display(30));
        title.setForeground(Theme.text());
        JLabel desc = new JLabel(controller.description());
        desc.setFont(Theme.font(Font.PLAIN, 13));
        desc.setForeground(Theme.muted());
        titles.add(title);
        titles.add(Box.createVerticalStrut(3));
        titles.add(desc);
        addButton = new AppButton("+  " + controller.addLabel(), AppButton.Variant.ACCENT);
        addButton.setName("crud.add");
        addButton.setToolTipText(controller.addLabel() + "  (Ctrl+N)");
        addButton.setVisible(controller.canAdd());
        JPanel addWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 6));
        addWrap.setOpaque(false);
        addWrap.add(addButton);
        header.add(titles, BorderLayout.CENTER);
        header.add(addWrap, BorderLayout.EAST);

        // ---------- toolbar
        Card toolbar = new Card(new BorderLayout(12, 0), 12);
        JPanel leftTools = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftTools.setOpaque(false);
        search = new SearchField(controller.searchPlaceholder());
        search.setName("crud.search");
        search.setPreferredSize(new Dimension(250, 38));
        leftTools.add(search);
        List<String> options = controller.filterOptions();
        filter = new JComboBox<>(options.toArray(new String[0]));
        filter.setName("crud.filter");
        filter.setPreferredSize(new Dimension(190, 38));
        filter.setVisible(!options.isEmpty());
        leftTools.add(filter);
        JPanel rightTools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightTools.setOpaque(false);
        for (ExtraAction<T> x : extras) {
            AppButton b = new AppButton(x.label(), x.variant());
            b.setName("crud.extra." + x.label());
            b.addActionListener(e -> runExtra(x));
            extraButtons.add(b);
            rightTools.add(b);
        }
        viewButton = new AppButton("View Details", AppButton.Variant.SECONDARY);
        editButton = new AppButton("Edit", AppButton.Variant.SECONDARY);
        deleteButton = new AppButton("Delete", AppButton.Variant.DANGER);
        viewButton.setName("crud.view");
        editButton.setName("crud.edit");
        deleteButton.setName("crud.delete");
        editButton.setVisible(controller.canEdit());
        deleteButton.setVisible(controller.canDelete());
        viewButton.setToolTipText("View the selected record  (Enter / double-click)");
        editButton.setToolTipText("Edit the selected record");
        deleteButton.setToolTipText("Delete the selected record  (Delete key)");
        rightTools.add(viewButton);
        rightTools.add(editButton);
        rightTools.add(deleteButton);
        toolbar.add(leftTools, BorderLayout.WEST);
        toolbar.add(rightTools, BorderLayout.EAST);
        // narrow window: search/filter on one row, action buttons on the next, so no button is pushed out of view
        Responsive.onWidth(toolbar, w -> {
            Insets in = toolbar.getInsets();
            boolean stack = leftTools.getPreferredSize().width + rightTools.getPreferredSize().width + 24 > w - in.left - in.right;
            BorderLayout bl = (BorderLayout) toolbar.getLayout();
            if (stack == (bl.getLayoutComponent(BorderLayout.NORTH) == leftTools)) {
                return;
            }
            toolbar.remove(leftTools);
            toolbar.remove(rightTools);
            toolbar.add(leftTools, stack ? BorderLayout.NORTH : BorderLayout.WEST);
            toolbar.add(rightTools, stack ? BorderLayout.SOUTH : BorderLayout.EAST);
            bl.setVgap(stack ? 10 : 0);
            toolbar.revalidate();
        });

        JPanel north = new JPanel(new BorderLayout(0, Theme.SPACE_MD));
        north.setOpaque(false);
        north.add(header, BorderLayout.NORTH);
        north.add(toolbar, BorderLayout.SOUTH);

        // ---------- table
        model = new RecordTableModel<>(controller.columns());
        table = new FitTable(model);
        table.setName("crud.table");
        sorter = new TableRowSorter<>(model);
        table.setRowSorter(sorter);
        for (int i = 0; i < controller.columns().size(); i++) {
            sorter.setSortable(i, controller.columns().get(i).kind() != com.javarice.gwds.ui.table.Column.Kind.IMAGE);
        }
        TableStyler.apply(table, controller.columns());
        tableScroll = new JScrollPane(table);
        tableScroll.setBorder(BorderFactory.createEmptyBorder());
        TableStyler.styleScrollPane(tableScroll);

        emptyNoData = new EmptyState("+  " + controller.addLabel(), AppButton.Variant.PRIMARY, this::onAdd);
        emptyNoData.setTexts(controller.emptyTitle(), controller.emptyHint());
        emptyNoData.setActionVisible(controller.canAdd());
        emptyNoMatch = new EmptyState("Clear search and filters", AppButton.Variant.SECONDARY, this::clearFilters);
        emptyNoMatch.setTexts("No matching records", "Nothing matches your search or filter. Try different keywords.");
        tableHolder.setOpaque(false);
        tableHolder.add(tableScroll, "table");
        tableHolder.add(emptyNoData, "empty");
        tableHolder.add(emptyNoMatch, "nomatch");

        Card tableCard = new Card(new BorderLayout(), 1);
        tableCard.setBorder(new EmptyBorder(7, 7, 11, 7)); // keeps the square table inside the rounded outline
        tableCard.add(tableHolder, BorderLayout.CENTER);

        // ---------- details side panel
        Card detailsCard = new Card(new BorderLayout(0, 10), 16);
        detailsCard.setPreferredSize(new Dimension(290, 100));
        JLabel detailsHeader = new JLabel("Record details");
        detailsHeader.setFont(Theme.font(Font.BOLD, 14));
        detailsHeader.setForeground(Theme.text());
        detailsHeader.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 3, 0, 0, Theme.ACCENT), new EmptyBorder(1, 8, 1, 0)));
        detailsCard.add(detailsHeader, BorderLayout.NORTH);
        detailsScroll = new JScrollPane(details);
        Theme.stripScrollPaneChrome(detailsScroll);
        detailsScroll.setOpaque(true);
        detailsScroll.setBackground(Theme.surface());
        detailsScroll.getViewport().setOpaque(true);
        detailsScroll.getViewport().setBackground(Theme.surface());
        detailsScroll.getVerticalScrollBar().setUnitIncrement(16);
        detailsScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        detailsCard.add(detailsScroll, BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(Theme.SPACE_MD, 0));
        center.setOpaque(false);
        center.add(tableCard, BorderLayout.CENTER);
        if (controller.showsDetailsPanel()) {
            center.add(detailsCard, BorderLayout.EAST);
        }

        countLabel.setFont(Theme.font(Font.PLAIN, 12));
        countLabel.setForeground(Theme.muted());
        JLabel keys = new JLabel("Double-click a row to view it" + (controller.canDelete() ? ", Del to delete" : "")
                + (controller.canAdd() ? ", Ctrl+N to add" : "") + ", F11 for full screen");
        keys.setFont(Theme.font(Font.PLAIN, 12));
        keys.setForeground(Theme.muted());
        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        JPanel southLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        southLeft.setOpaque(false);
        southLeft.add(countLabel);
        AppButton exportCsv = new AppButton("Export CSV", AppButton.Variant.SECONDARY).compact();
        exportCsv.setName("crud.exportCsv");
        exportCsv.setToolTipText("Export visible rows to a CSV spreadsheet");
        exportCsv.addActionListener(e -> com.javarice.gwds.util.ExportUtil.exportTableToCsv(this, table, controller.title()));
        southLeft.add(exportCsv);
        south.add(southLeft, BorderLayout.WEST);
        south.add(keys, BorderLayout.EAST);

        add(north, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);

        wireEvents();
        refresh();
    }

    private void wireEvents() {
        addButton.addActionListener(e -> onAdd());
        viewButton.addActionListener(e -> onView());
        editButton.addActionListener(e -> onEdit());
        deleteButton.addActionListener(e -> onDelete());
        filter.addActionListener(e -> applyFilter());
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                applyFilter();
            }
        });
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onSelectionChanged();
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.rowAtPoint(e.getPoint()) >= 0) {
                    onView();
                }
            }
        });
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "crud.delete");
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "crud.view");
        table.getActionMap().put("crud.delete", action(this::onDelete));
        table.getActionMap().put("crud.view", action(this::onView));
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_N, KeyEvent.CTRL_DOWN_MASK), "crud.add");
        getActionMap().put("crud.add", action(this::onAdd));
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_F, KeyEvent.CTRL_DOWN_MASK), "crud.search");
        getActionMap().put("crud.search", action(() -> {
            search.requestFocusInWindow();
            search.selectAll();
        }));
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_E, KeyEvent.CTRL_DOWN_MASK), "crud.edit");
        getActionMap().put("crud.edit", action(this::onEdit));
        search.registerKeyboardAction(e -> {
            search.setText("");
            applyFilter();
        }, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_FOCUSED);
    }

    private static AbstractAction action(Runnable r) {
        return new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                r.run();
            }
        };
    }

    // ---------------------------------------------------------------- READ

    /** Reloads the table from the in-memory collection, keeping filter options & selection current. */
    @Override
    public final void refresh() {
        T selected = getSelected();
        syncFilterOptions();
        model.setRows(controller.loadAll());
        applyFilter();
        if (selected != null) {
            selectRecord(selected);
        }
        onSelectionChanged();
        if (SwingUtilities.getWindowAncestor(this) instanceof com.javarice.gwds.ui.ConsoleFrame cf) {
            cf.refreshBadges();
        }
    }

    private void syncFilterOptions() {
        List<String> latest = controller.filterOptions();
        if (latest.isEmpty()) {
            return;
        }
        boolean same = latest.size() == filter.getItemCount();
        for (int i = 0; same && i < latest.size(); i++) {
            if (!latest.get(i).equals(filter.getItemAt(i))) {
                same = false;
            }
        }
        if (same) {
            return;
        }
        Object prev = filter.getSelectedItem();
        java.awt.event.ActionListener[] listeners = filter.getActionListeners();
        for (java.awt.event.ActionListener l : listeners) {
            filter.removeActionListener(l);
        }
        filter.removeAllItems();
        for (String opt : latest) {
            filter.addItem(opt);
        }
        if (prev != null && latest.contains(prev)) {
            filter.setSelectedItem(prev);
        } else if (filter.getItemCount() > 0) {
            filter.setSelectedIndex(0);
        }
        for (java.awt.event.ActionListener l : listeners) {
            filter.addActionListener(l);
        }
    }

    /** Deep-link helper: applies a filter preset (if present) and selects a specific record ID. */
    public void applyPresetAndSelect(String filterPreset, Integer recordId) {
        search.setText("");
        if (filterPreset != null && !filterPreset.isBlank()) {
            for (int i = 0; i < filter.getItemCount(); i++) {
                if (filterPreset.equalsIgnoreCase(filter.getItemAt(i))) {
                    filter.setSelectedIndex(i);
                    break;
                }
            }
        } else if (filter.getItemCount() > 0) {
            filter.setSelectedIndex(0);
        }
        applyFilter();
        if (recordId != null) {
            for (T row : model.getRows()) {
                if (controller.idOf(row) == recordId) {
                    selectRecord(row);
                    break;
                }
            }
        }
    }

    private void applyFilter() {
        String text = search.getText().trim().toLowerCase();
        String option = filter.getItemCount() == 0 ? null : (String) filter.getSelectedItem();
        boolean filtering = option != null && filter.getSelectedIndex() > 0;
        sorter.setRowFilter(new RowFilter<RecordTableModel<T>, Integer>() {
            @Override
            public boolean include(Entry<? extends RecordTableModel<T>, ? extends Integer> entry) {
                T row = model.getRow(entry.getIdentifier());
                if (!text.isEmpty() && !controller.searchText(row).contains(text)) {
                    return false;
                }
                return !filtering || controller.matchesFilter(row, option);
            }
        });
        String card;
        if (model.getRowCount() == 0) {
            card = "empty";
        } else if (table.getRowCount() == 0) {
            card = "nomatch";
        } else {
            card = "table";
        }
        visibleCard = card;
        cards.show(tableHolder, card);
        String noun = controller.title().toLowerCase().replaceFirst("^my ", ""); // "3 orders", not "3 my orders"
        countLabel.setText(table.getRowCount() == model.getRowCount()
                ? model.getRowCount() + " " + noun + (controller.savesToDatabase() ? " in MySQL" : " in memory (demo)")
                : "Showing " + table.getRowCount() + " of " + model.getRowCount() + " " + noun);
        onSelectionChanged();
    }

    private void clearFilters() {
        search.setText("");
        if (filter.getItemCount() > 0) {
            filter.setSelectedIndex(0);
        }
        applyFilter();
    }

    public T getSelected() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return null;
        }
        return model.getRow(table.convertRowIndexToModel(viewRow));
    }

    /** Selects the record in the table; returns false if it is not visible. */
    public boolean selectRecord(T record) {
        int modelIndex = model.indexOf(record);
        if (modelIndex < 0) {
            return false;
        }
        int viewIndex = table.convertRowIndexToView(modelIndex);
        if (viewIndex < 0) {
            return false;
        }
        table.setRowSelectionInterval(viewIndex, viewIndex);
        table.scrollRectToVisible(table.getCellRect(viewIndex, 0, true));
        return true;
    }

    @Override
    public void refreshTheme() {
        table.setBackground(Theme.surface());
        TableStyler.styleScrollPane(tableScroll);
        detailsScroll.setBackground(Theme.surface());
        detailsScroll.getViewport().setBackground(Theme.surface());
        onSelectionChanged();
    }

    private void onSelectionChanged() {
        T sel = getSelected();
        viewButton.setEnabled(sel != null);
        editButton.setEnabled(sel != null);
        deleteButton.setEnabled(sel != null);
        for (int i = 0; i < extras.size(); i++) {
            extraButtons.get(i).setEnabled(extras.get(i).isEnabledFor(sel));
        }
        if (sel == null) {
            details.showPlaceholder(model.getRowCount() > 0
                    ? "Select a record from the table to see its full details here."
                    : controller.canAdd() ? "There are no records yet. Use \"" + controller.addLabel() + "\" to create one."
                    : "There are no records yet.");
        } else {
            details.show(controller.details(sel));
        }
    }

    private Window owner() {
        return SwingUtilities.getWindowAncestor(this);
    }

    private T requireSelection(String action) {
        T sel = getSelected();
        if (sel == null) {
            Toast.info(this, "Please select a " + controller.entityName().toLowerCase() + " in the table to " + action + ".");
        }
        return sel;
    }

    private void onView() {
        T sel = requireSelection("view its details");
        if (sel == null) {
            return;
        }
        showDetailsDialog(controller.details(sel));
    }

    private void showDetailsDialog(RecordDetails d) {
        JDialog dialog = new JDialog(owner(), controller.entityName() + " Details", JDialog.ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.surface());
        JPanel topStripe = new JPanel() {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                g2.setPaint(new java.awt.GradientPaint(0f, 0f, Theme.ACCENT, getWidth(), 0f, Theme.ACCENT_HOVER));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        topStripe.setPreferredSize(new Dimension(10, 4));
        root.add(topStripe, BorderLayout.NORTH);
        DetailsView view = new DetailsView(420);
        view.show(d);
        view.setBorder(new EmptyBorder(20, 24, 12, 24));
        JScrollPane sp = new JScrollPane(view);
        Theme.stripScrollPaneChrome(sp);
        sp.setOpaque(true);
        sp.setBackground(Theme.surface());
        sp.getViewport().setOpaque(true);
        sp.getViewport().setBackground(Theme.surface());
        sp.getVerticalScrollBar().setUnitIncrement(16);
        root.add(sp, BorderLayout.CENTER);
        AppButton close = new AppButton("Close", AppButton.Variant.PRIMARY);
        close.addActionListener(e -> dialog.dispose());
        AppButton print = new AppButton("Print / Save PDF", AppButton.Variant.SECONDARY);
        print.setName("details.print");
        print.addActionListener(e -> com.javarice.gwds.util.ExportUtil.printDetails(dialog, d));
        AppButton copy = new AppButton("Copy Details", AppButton.Variant.SECONDARY);
        copy.setName("details.copy");
        copy.addActionListener(e -> {
            java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new java.awt.datatransfer.StringSelection(plainText(d)), null);
            Toast.success(dialog.getContentPane(), d.getTitle() + " details copied to the clipboard.");
        });
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setBackground(Theme.canvas());
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.border()), new EmptyBorder(14, 24, 14, 24)));
        footer.add(print);
        footer.add(copy);
        footer.add(close);
        root.add(footer, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(close);
        dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.pack();
        dialog.setSize(new Dimension(Math.max(540, dialog.getWidth() + 30), Math.min(dialog.getHeight() + 20, 680)));
        dialog.setLocationRelativeTo(owner());
        dialog.setVisible(true);
    }

    /** The details as plain text, for the clipboard. */
    static String plainText(RecordDetails d) {
        StringBuilder sb = new StringBuilder(d.getTitle());
        if (d.getSubtitle() != null && !d.getSubtitle().isEmpty()) {
            sb.append('\n').append(d.getSubtitle());
        }
        if (d.getStatus() != null && !d.getStatus().isEmpty()) {
            sb.append("\nStatus: ").append(d.getStatus());
        }
        for (RecordDetails.Row r : d.getRows()) {
            if (r.section) {
                sb.append("\n\n").append(r.label.toUpperCase());
            } else {
                sb.append('\n').append(r.label).append(": ").append(r.value);
            }
        }
        if (!d.getExtraText().isEmpty()) {
            sb.append("\n\n").append(d.getExtraTitle().toUpperCase());
            for (String line : d.getExtraText()) {
                sb.append("\n- ").append(line);
            }
        }
        return sb.toString();
    }

    // ---------------------------------------------------------------- CREATE / UPDATE / DELETE

    private void onAdd() {
        if (!controller.canAdd()) {
            return;
        }
        T created = controller.create(owner());
        if (created == null) {
            return;
        }
        refresh();
        if (!selectRecord(created)) {
            clearFilters();
            selectRecord(created);
        }
        Toast.success(this, controller.entityName() + " \"" + controller.label(created) + "\" was created successfully.");
    }

    private void onEdit() {
        if (!controller.canEdit()) {
            return;
        }
        T sel = requireSelection("edit it");
        if (sel == null) {
            return;
        }
        T updated = controller.edit(owner(), sel);
        if (updated == null) {
            return;
        }
        refresh();
        if (!selectRecord(updated)) {
            clearFilters();
            selectRecord(updated);
        }
        Toast.success(this, controller.entityName() + " \"" + controller.label(updated) + "\" was updated successfully.");
    }

    private void onDelete() {
        if (!controller.canDelete()) {
            return;
        }
        T sel = requireSelection("delete it");
        if (sel == null) {
            return;
        }
        String label = controller.label(sel);
        if (!controller.confirmDelete(owner(), sel)) {
            return;
        }
        UiAsync.run(this, controller.savesToDatabase(),
                () -> {
                    controller.performDelete(sel);
                    return Boolean.TRUE;
                },
                ok -> {
                    table.clearSelection();
                    refresh();
                    Toast.success(this, controller.entityName() + " \"" + label + "\" was deleted.");
                },
                e -> Dialogs.error(owner(), "Cannot delete " + controller.entityName().toLowerCase(), e.getMessage()),
                null,
                deleteButton);
    }

    private void runExtra(ExtraAction<T> x) {
        T sel = requireSelection(x.label().toLowerCase());
        if (sel == null) {
            return;
        }
        int idx = extras.indexOf(x);
        AppButton trigger = idx >= 0 && idx < extraButtons.size() ? extraButtons.get(idx) : null;
        if (x.runsInBackground()) {
            UiAsync.run(this, controller.savesToDatabase(),
                    () -> x.perform(owner(), sel),
                    message -> {
                        if (message != null) {
                            refresh();
                            selectRecord(sel);
                            Toast.success(this, message);
                        }
                    },
                    e -> Dialogs.error(owner(), x.label(), e.getMessage()),
                    null,
                    trigger);
            return;
        }
        try {
            String message = x.perform(owner(), sel);
            if (message != null) {
                refresh();
                selectRecord(sel);
                Toast.success(this, message);
            }
        } catch (ValidationException e) {
            Dialogs.error(owner(), x.label(), e.getMessage());
        } catch (RuntimeException e) {
            Dialogs.error(owner(), x.label(), e.getMessage() == null ? e.toString() : e.getMessage());
        }
    }

    // ---------------------------------------------------------------- accessors for tests

    public JTable getTable() {
        return table;
    }

    public RecordTableModel<T> getModel() {
        return model;
    }

    public SearchField getSearchField() {
        return search;
    }

    public JComboBox<String> getFilter() {
        return filter;
    }

    public AppButton getAddButton() {
        return addButton;
    }

    public AppButton getEditButton() {
        return editButton;
    }

    public AppButton getDeleteButton() {
        return deleteButton;
    }

    public AppButton getViewButton() {
        return viewButton;
    }

    public List<AppButton> getExtraButtons() {
        return extraButtons;
    }

    public String getVisibleCard() {
        return visibleCard;
    }

    public ModuleController<T> getController() {
        return controller;
    }
}
