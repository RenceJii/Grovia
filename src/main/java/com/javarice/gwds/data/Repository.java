package com.javarice.gwds.data;

import com.javarice.gwds.model.Identifiable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * Generic collection of records, indexed by id in a LinkedHashMap (keeps insertion order and
 * gives O(1) lookups). In database mode the records are the working copy of the MySQL tables:
 * the persistence layer loads them and writes every change back (see data.db.Persistence).
 */
public class Repository<T extends Identifiable> {

    private final Map<Integer, T> records = new LinkedHashMap<>();
    private final IdSequence ids;

    public Repository(int firstId) {
        this(new IdSequence(firstId));
    }

    public Repository(IdSequence ids) {
        this.ids = ids;
    }

    /** Assigns the next id to the record and stores it. */
    public synchronized T insert(T record) {
        record.setId(ids.next());
        records.put(record.getId(), record);
        return record;
    }

    /** Stores a record that already has its id (loaded from the database). */
    public synchronized void put(T record) {
        records.put(record.getId(), record);
        ids.advancePast(record.getId());
    }

    /** New ids will be above {@code usedId} (an id taken outside the app, for example). */
    public synchronized void advanceIdsPast(int usedId) {
        ids.advancePast(usedId);
    }

    /** Removes every record whose id is not in {@code keep}, then orders the rest by id. */
    public synchronized void retainIdsInOrder(Set<Integer> keep) {
        records.keySet().retainAll(keep);
        Map<Integer, T> sorted = new TreeMap<>(records);
        records.clear();
        records.putAll(sorted);
    }

    public synchronized Optional<T> findById(int id) {
        return Optional.ofNullable(records.get(id));
    }

    public synchronized boolean exists(int id) {
        return records.containsKey(id);
    }

    /** Returns a copy so callers cannot modify the internal collection directly. */
    public synchronized List<T> findAll() {
        return new ArrayList<>(records.values());
    }

    public synchronized boolean delete(int id) {
        return records.remove(id) != null;
    }

    public synchronized int count() {
        return records.size();
    }
}
