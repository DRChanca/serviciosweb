package com.example.clinica.dto.cita;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * Modificación de cita. {@code pacienteId} se ignora cuando actualiza un PACIENTE (se usa el del JWT)
 * y es obligatorio cuando actualiza un MEDICO/ENFERMERO.
 */
public record UpdateCitaRequest(
        @NotNull(message = "El profesionalId es obligatorio")
        Long profesionalId,

        Long pacienteId,

        @NotNull(message = "La fecha de la cita es obligatoria")
        LocalDateTime fecha
) {
}
