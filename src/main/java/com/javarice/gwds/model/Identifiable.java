package com.javarice.gwds.model;

/**
 * Every record kept in an in-memory repository exposes a numeric identifier.
 */
public interface Identifiable {

    int getId();

    void setId(int id);
}
