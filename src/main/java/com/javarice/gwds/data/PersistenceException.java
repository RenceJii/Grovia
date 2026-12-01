package com.javarice.gwds.data;

/**
 * The database could not save a change. Its message is written for the person using the app;
 * the service layer shows it the same way as a validation message.
 */
public class PersistenceException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public PersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
