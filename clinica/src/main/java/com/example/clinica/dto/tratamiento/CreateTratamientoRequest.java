package com.example.clinica.dto.tratamiento;

import com.example.clinica.model.EstadoTratamiento;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** El profesional se obtiene siempre del JWT del médico o enfermero autenticado. */
public record CreateTratamientoRequest(
        @NotBlank(message = "El nombre del tratamiento es obligatorio")
        @Size(max = 150, message = "El nombre no puede superar 150 caracteres")
        String nombre,

        @NotNull(message = "El pacienteId es obligatorio")
        Long pacienteId,

        EstadoTratamiento estado
) {
}
