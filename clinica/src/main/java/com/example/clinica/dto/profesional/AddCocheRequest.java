package com.example.clinica.dto.profesional;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddCocheRequest(
        @NotBlank(message = "La matrícula es obligatoria")
        @Size(max = 20, message = "La matrícula no puede superar 20 caracteres")
        String matricula
) {
}
