package com.example.garaje.dto.estancia;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record CreateEstanciaRequest(
        @NotBlank(message = "La matrícula es obligatoria")
        @Size(max = 20, message = "La matrícula no puede superar 20 caracteres")
        String matricula,

        LocalDateTime horaLlegada,

        LocalDateTime horaSalida
) {
}
