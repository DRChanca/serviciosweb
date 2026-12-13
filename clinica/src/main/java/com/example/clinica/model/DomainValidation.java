package com.example.clinica.model;

/** Validaciones de invariantes comunes usadas en los callbacks {@code @PrePersist}/{@code @PreUpdate}. */
final class DomainValidation {

    private DomainValidation() {
    }

    /** Devuelve el texto recortado o lanza {@link IllegalArgumentException} si es nulo o está en blanco. */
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
