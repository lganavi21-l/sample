package com.example.marriagehall.exception;

/** Thrown when a business rule is violated (date, capacity, rent, status ...). */
public class InvalidBookingException extends RuntimeException {

    public InvalidBookingException(String message) {
        super(message);
    }
}
