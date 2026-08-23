package com.kazim.urlshortener.exception;

public class AliasTakenException extends RuntimeException {

    public AliasTakenException(String alias) {
        super("Custom alias already taken: " + alias);
    }
}
