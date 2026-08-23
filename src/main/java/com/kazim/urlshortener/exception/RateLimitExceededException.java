package com.kazim.urlshortener.exception;

public class RateLimitExceededException extends RuntimeException {

    public RateLimitExceededException() {
        super("Rate limit exceeded. Try again later.");
    }
}
