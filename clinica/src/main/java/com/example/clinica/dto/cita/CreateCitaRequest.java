package com.example.clinica.dto.cita;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/** Alta de cita: el {@code pacienteId} se obtiene siempre del JWT del paciente autenticado. */
public record CreateCitaRequest(
        @NotNull(message = "El profesionalId es obligatorio")
        Long profesionalId,

        @NotNull(message = "La fecha de la cita es obligatoria")
        LocalDateTime fecha
) {
}
