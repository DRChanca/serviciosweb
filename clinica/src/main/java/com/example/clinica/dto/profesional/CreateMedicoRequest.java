package com.example.clinica.dto.profesional;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateMedicoRequest(
        @NotBlank(message = "El nombre del profesional es obligatorio")
        @Size(max = 150, message = "El nombre no puede superar 150 caracteres")
        String nombre,

        @NotBlank(message = "El número de registro es obligatorio")
        @Size(max = 100, message = "El número de registro no puede superar 100 caracteres")
        String numeroRegistro,

        Long usuarioId
) {
}
