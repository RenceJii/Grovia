package com.javarice.gwds.data;

/**
 * Where the changes of one service call go when it finishes. In demo mode nothing is saved
 * ({@link #NONE}); in database mode {@code data.db.Persistence} writes them to MySQL.
 */
public interface UnitOfWork {

    /** Demo mode: changes stay in memory only. */
    UnitOfWork NONE = new UnitOfWork() {
        @Override
        public void commit(DataStore store) {
        }

        @Override
        public void rollback(DataStore store) {
        }
    };

    /**
     * Saves every change made to the store since the last commit, all or nothing.
     *
     * @throws PersistenceException when nothing could be saved (the database was rolled back)
     */
    void commit(DataStore store);

    /** Undoes every in-memory change made since the last commit. */
    void rollback(DataStore store);
}
