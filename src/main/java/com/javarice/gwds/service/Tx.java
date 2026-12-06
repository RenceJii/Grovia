package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.data.PersistenceException;

/**
 * Transaction boundary of the service layer. Every public service method that changes data runs
 * its work through {@link #run}: when the outermost call finishes, all of its changes are saved
 * together (one database transaction); when it fails, none are, and the in-memory records are
 * put back as they were. Calls made inside another service call join that call's transaction.
 * Demo mode keeps the previous behaviour: changes stay in memory.
 * <p>
 * Writes come from the Swing event thread only, so there is one transaction at a time.
 */
final class Tx {

    @FunctionalInterface
    interface Work<T> {
        T run() throws ValidationException;
    }

    private Tx() {
    }

    static <T> T run(DataStore store, Work<T> work) throws ValidationException {
        synchronized (store) {
            if (store.inTransaction()) {
                return work.run();
            }
            store.beginTransaction();
            try {
                T result = work.run();
                store.commit();
                return result;
            } catch (PersistenceException e) {
                rollback(store, e);
                throw new ValidationException(e.getMessage());
            } catch (ValidationException | RuntimeException e) {
                rollback(store, e);
                throw e;
            } finally {
                store.endTransaction();
            }
        }
    }

    private static void rollback(DataStore store, Exception cause) {
        try {
            store.rollback();
        } catch (RuntimeException e) {
            cause.addSuppressed(e);
        }
    }
}
