package com.javarice.gwds.data;

/**
 * Hands out record ids in increasing order. Several repositories may share one sequence:
 * customers, suppliers, administrators and riders all draw from the same user sequence,
 * because they share one primary key in the database's users table.
 */
public final class IdSequence {

    private int next;

    public IdSequence(int first) {
        this.next = first;
    }

    public int next() {
        return next++;
    }

    /** After loading saved records: the next id handed out is above every id already used. */
    public void advancePast(int usedId) {
        if (usedId >= next) {
            next = usedId + 1;
        }
    }
}
