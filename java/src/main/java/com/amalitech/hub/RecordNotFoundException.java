package com.amalitech.hub;

/** An update, delete or lookup named a record that does not exist. */
public class RecordNotFoundException extends DataAccessException {
    private static final long serialVersionUID = 1L;

    public RecordNotFoundException(String message) {
        super(message);
    }
}
