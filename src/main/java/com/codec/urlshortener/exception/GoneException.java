package com.codec.urlshortener.exception;

public class GoneException extends RuntimeException {
    public GoneException(String message) {
        super(message);
    }
}
