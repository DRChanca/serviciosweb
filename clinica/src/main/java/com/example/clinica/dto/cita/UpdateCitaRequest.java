package com.example.clinica.dto.cita;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record UpdateCitaRequest(
        @NotNull(message = "El profesionalId es obligatorio")
        Long profesionalId,

        Long pacienteId,

        @NotNull(message = "La fecha de la cita es obligatoria")
        LocalDateTime fecha
) {
}
