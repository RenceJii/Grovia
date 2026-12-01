package com.javarice.gwds.ui.components;

import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.function.IntConsumer;
import javax.swing.JComponent;

/**
 * Runs a layout adjustment whenever a component's width changes, so screens can switch
 * between wide and narrow arrangements when the window is resized.
 */
public final class Responsive {

    private Responsive() {
    }

    public static void onWidth(JComponent c, IntConsumer apply) {
        c.addComponentListener(new ComponentAdapter() {
            private int last = -1;

            @Override
            public void componentResized(ComponentEvent e) {
                if (c.getWidth() != last) {
                    last = c.getWidth();
                    apply.accept(last);
                }
            }
        });
    }
}
