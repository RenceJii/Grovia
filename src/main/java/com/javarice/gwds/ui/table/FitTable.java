package com.javarice.gwds.ui.table;

import java.awt.Container;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.table.TableModel;

/**
 * JTable that fills the available width, but scrolls horizontally instead of squeezing
 * columns when the window is narrower than the columns' preferred widths.
 */
public class FitTable extends JTable {

    private int hoverRow = -1;

    public FitTable(TableModel model) {
        super(model);
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override
            public void mouseMoved(java.awt.event.MouseEvent e) {
                setHoverRow(rowAtPoint(e.getPoint()));
            }
        });
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                setHoverRow(-1);
            }
        });
    }

    /** Row under the mouse, or -1; the renderers tint it pale yellow. */
    public int getHoverRow() {
        return hoverRow;
    }

    private void setHoverRow(int row) {
        if (row != hoverRow) {
            int old = hoverRow;
            hoverRow = row;
            repaintRow(old);
            repaintRow(row);
        }
    }

    private void repaintRow(int row) {
        if (row >= 0 && row < getRowCount()) {
            repaint(getCellRect(row, 0, true).union(getCellRect(row, getColumnCount() - 1, true)));
        }
    }

    /** Draws a 3px yellow marker on the left edge of the selected row. */
    @Override
    protected void paintComponent(java.awt.Graphics g) {
        super.paintComponent(g);
        int row = getSelectedRow();
        if (row >= 0) {
            java.awt.Rectangle r = getCellRect(row, 0, true);
            g.setColor(com.javarice.gwds.ui.theme.Theme.ACCENT);
            g.fillRect(0, r.y, 3, r.height);
        }
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        Container parent = getParent();
        if (parent instanceof JViewport) {
            int preferred = 0;
            for (int i = 0; i < getColumnModel().getColumnCount(); i++) {
                preferred += getColumnModel().getColumn(i).getPreferredWidth();
            }
            return preferred < parent.getWidth();
        }
        return super.getScrollableTracksViewportWidth();
    }
}
