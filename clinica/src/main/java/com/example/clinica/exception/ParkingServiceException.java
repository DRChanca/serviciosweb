package com.example.clinica.exception;

public class ParkingServiceException extends RuntimeException {
    public ParkingServiceException(String message) {
        super(message);
    }

    public ParkingServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
