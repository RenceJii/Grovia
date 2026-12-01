package com.javarice.gwds.ui.components;

import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.KeyStroke;

/**
 * F11 full screen for a frame: F11 toggles, Esc leaves full screen. The frame loses its title
 * bar and covers the whole monitor (taskbar included); leaving restores the previous size,
 * position and maximized state.
 */
public final class FullScreen {

    private static final String KEY = "grovia.fullscreen";

    private FullScreen() {
    }

    public static void install(JFrame frame) {
        JComponent root = frame.getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0), "fullscreen.toggle");
        root.getActionMap().put("fullscreen.toggle", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                toggle(frame);
            }
        });
        // Esc only leaves full screen; dialogs keep their own Esc because this binding is on the frame
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "fullscreen.exit");
        root.getActionMap().put("fullscreen.exit", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (isFullScreen(frame)) {
                    toggle(frame);
                }
            }
        });
    }

    public static boolean isFullScreen(JFrame frame) {
        return frame.getRootPane().getClientProperty(KEY) != null;
    }

    public static void toggle(JFrame frame) {
        JComponent root = frame.getRootPane();
        Object saved = root.getClientProperty(KEY);
        // a frame's decoration can only change while it is not displayable
        if (saved == null) {
            State s = new State(frame.getBounds(), frame.getExtendedState());
            Rectangle screen = frame.getGraphicsConfiguration().getBounds();
            frame.dispose();
            frame.setUndecorated(true);
            frame.setExtendedState(JFrame.NORMAL);
            frame.setBounds(screen);
            root.putClientProperty(KEY, s);
            frame.setVisible(true);
            Toast.info(frame.getRootPane(), "Full screen. Press F11 or Esc to exit.");
        } else {
            State s = (State) saved;
            frame.dispose();
            frame.setUndecorated(false);
            frame.setBounds(s.bounds);
            frame.setExtendedState(s.extendedState);
            root.putClientProperty(KEY, null);
            frame.setVisible(true);
        }
        frame.toFront();
        frame.requestFocus();
    }

    private static final class State {
        final Rectangle bounds;
        final int extendedState;

        State(Rectangle bounds, int extendedState) {
            this.bounds = bounds;
            this.extendedState = extendedState;
        }
    }
}
