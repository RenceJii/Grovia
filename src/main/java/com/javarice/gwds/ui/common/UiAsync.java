package com.javarice.gwds.ui.common;

import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Window;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * Runs MySQL / PBKDF2 work off the Swing Event Dispatch Thread via {@link SwingWorker} when
 * backed by a database, keeping the UI responsive without breaking synchronous in-memory tests.
 */
public final class UiAsync {

    @FunctionalInterface
    public interface Work<T> {
        T execute() throws ValidationException;
    }

    private UiAsync() {
    }

    public static <T> void run(Component anchor, boolean async, Work<T> work,
                               Consumer<T> onSuccess, Consumer<ValidationException> onValidation,
                               Consumer<RuntimeException> onUnexpected, JComponent... busyControls) {
        if (!async) {
            try {
                onSuccess.accept(work.execute());
            } catch (ValidationException ex) {
                onValidation.accept(ex);
            } catch (RuntimeException ex) {
                if (onUnexpected != null) {
                    onUnexpected.accept(ex);
                } else {
                    throw ex;
                }
            }
            return;
        }

        Window win = anchor instanceof Window ? (Window) anchor
                : (anchor == null ? null : SwingUtilities.getWindowAncestor(anchor));
        Cursor prevCursor = win == null ? null : win.getCursor();
        boolean[] prevEnabled = new boolean[busyControls.length];
        for (int i = 0; i < busyControls.length; i++) {
            if (busyControls[i] != null) {
                prevEnabled[i] = busyControls[i].isEnabled();
                busyControls[i].setEnabled(false);
            }
        }
        if (win != null) {
            win.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        }

        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return work.execute();
            }

            @Override
            protected void done() {
                if (win != null) {
                    win.setCursor(prevCursor != null ? prevCursor : Cursor.getDefaultCursor());
                }
                for (int i = 0; i < busyControls.length; i++) {
                    if (busyControls[i] != null) {
                        busyControls[i].setEnabled(prevEnabled[i]);
                    }
                }
                try {
                    onSuccess.accept(get());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ex) {
                    Throwable cause = ex.getCause();
                    if (cause instanceof ValidationException ve) {
                        onValidation.accept(ve);
                    } else if (cause instanceof RuntimeException re) {
                        if (onUnexpected != null) {
                            onUnexpected.accept(re);
                        } else {
                            com.javarice.gwds.ui.components.Dialogs.error(win, "Unexpected Error",
                                    re.getMessage() == null || re.getMessage().isBlank() ? re.toString() : re.getMessage());
                        }
                    } else if (cause instanceof Error err) {
                        throw err;
                    } else if (onUnexpected != null) {
                        onUnexpected.accept(new RuntimeException(cause));
                    } else {
                        com.javarice.gwds.ui.components.Dialogs.error(win, "Unexpected Error",
                                cause == null ? "An unexpected error occurred." : String.valueOf(cause.getMessage()));
                    }
                }
            }
        }.execute();
    }

    /**
     * Fetches committed rows from MySQL off the EDT and applies them to {@code DataStore} on the
     * EDT right before running {@code onEdt}, preventing torn reads or concurrent list mutations.
     */
    public static void syncAndRefresh(Services services, Runnable onEdt) {
        syncAndRefresh(services, ok -> {
            if (onEdt != null) {
                onEdt.run();
            }
        });
    }

    /** Two-phase EDT-safe sync that passes whether the sync succeeded to {@code onEdt}. */
    public static void syncAndRefresh(Services services, Consumer<Boolean> onEdt) {
        if (services == null || !services.savesToDatabase()) {
            if (onEdt != null) {
                onEdt.accept(Boolean.TRUE);
            }
            return;
        }
        new SwingWorker<Object, Void>() {
            @Override
            protected Object doInBackground() {
                return services.fetchSyncSnapshot();
            }

            @Override
            protected void done() {
                boolean synced = false;
                try {
                    Object snap = get();
                    if (snap != null) {
                        synced = services.applySyncSnapshot(snap);
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException | RuntimeException ignored) {
                    synced = false;
                }
                if (onEdt != null) {
                    onEdt.accept(synced);
                }
            }
        }.execute();
    }
}
