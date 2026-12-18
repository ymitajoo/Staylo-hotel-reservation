package com.hotel.db;

/** Unchecked wrapper for SQLException so business code never depends on java.sql. */
public class DataAccessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
