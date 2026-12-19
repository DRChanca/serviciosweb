package com.example.clinica.model;

final class DomainValidation {

    private DomainValidation() {
    }

    static String requireText(String value, String campo) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("El " + campo + " es obligatorio");
        }
        return value.trim();
    }

    static <T> T requireNonNull(T value, String campo) {
        if (value == null) {
            throw new IllegalArgumentException("El campo " + campo + " es obligatorio");
        }
        return value;
    }
}
