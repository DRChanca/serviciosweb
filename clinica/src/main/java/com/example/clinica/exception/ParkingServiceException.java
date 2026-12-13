package com.example.clinica.exception;

/** Fallo al comunicarse con el servicio de parking (Garaje): red, autenticación o error inesperado. */
public class ParkingServiceException extends RuntimeException {
    public ParkingServiceException(String message) {
        super(message);
    }

    public ParkingServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
