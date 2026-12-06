package com.example.marriagehall.exception;

/** Thrown when a hall is already booked on the requested date. */
public class DoubleBookingException extends RuntimeException {

    public DoubleBookingException(String message) {
        super(message);
    }
}
