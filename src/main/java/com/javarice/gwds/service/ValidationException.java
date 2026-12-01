package com.javarice.gwds.service;

/**
 * Thrown by service classes when a record is invalid or an operation is not allowed.
 * The message is written for the end user and shown in the UI. It can also name the input
 * field it is about, so a form can move focus there without reading the message text.
 */
public class ValidationException extends Exception {

    private final String field;

    public ValidationException(String message) {
        this(message, null);
    }

    /** @param field the input the message is about (for example "username"), or null */
    public ValidationException(String message, String field) {
        super(message);
        this.field = field;
    }

    /** The input field this error is about, or null when it is not about one field. */
    public String getField() {
        return field;
    }
}
