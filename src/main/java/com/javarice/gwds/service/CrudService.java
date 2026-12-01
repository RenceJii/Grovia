package com.javarice.gwds.service;

import java.util.List;
import java.util.Optional;

/**
 * Contract shared by every module that manages records.
 *
 * @param <T> record type
 * @param <D> draft type collected by the form (often the record type itself)
 */
public interface CrudService<T, D> {

    /** CREATE: validates the draft and adds a new record to the in-memory collection. */
    T create(D draft) throws ValidationException;

    /** READ: all records. */
    List<T> findAll();

    /** READ: one record. */
    Optional<T> findById(int id);

    /** UPDATE: validates the draft and applies it to the existing record. */
    T update(int id, D draft) throws ValidationException;

    /** DELETE: removes the record, unless other records still depend on it. */
    void delete(int id) throws ValidationException;
}
