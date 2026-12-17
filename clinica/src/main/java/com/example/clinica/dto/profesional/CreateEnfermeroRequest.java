package com.example.clinica.dto.profesional;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateEnfermeroRequest(
        @NotBlank(message = "El nombre del profesional es obligatorio")
        @Size(max = 150, message = "El nombre no puede superar 150 caracteres")
        String nombre,

        Long usuarioId
) {
}
