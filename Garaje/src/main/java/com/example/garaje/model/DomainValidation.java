package com.example.garaje.model;

import java.util.Locale;

/** Reglas de validación y normalización compartidas por las entidades del dominio. */
final class DomainValidation {

    private DomainValidation() {
    }

    static String requireText(String value, String campo) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("El " + campo + " es obligatorio");
        }
        return value.trim();
    }

    static String normalizeMatricula(String matricula) {
        if (matricula == null) {
            return null;
        }
        return matricula.trim().toUpperCase(Locale.ROOT);
    }

    static <T> T requireNonNull(T value, String campo) {
        if (value == null) {
            throw new IllegalArgumentException("El campo " + campo + " es obligatorio");
        }
        return value;
    }
}
