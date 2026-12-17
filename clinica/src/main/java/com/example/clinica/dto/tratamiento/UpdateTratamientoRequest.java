package com.example.clinica.dto.tratamiento;

import com.example.clinica.model.EstadoTratamiento;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Si {@code profesionalId} es nulo se usa el del profesional autenticado. */
public record UpdateTratamientoRequest(
        @NotBlank(message = "El nombre del tratamiento es obligatorio")
        @Size(max = 150, message = "El nombre no puede superar 150 caracteres")
        String nombre,

        Long profesionalId,

        @NotNull(message = "El pacienteId es obligatorio")
        Long pacienteId,

        @NotNull(message = "El estado del tratamiento es obligatorio")
        EstadoTratamiento estado
) {
}
