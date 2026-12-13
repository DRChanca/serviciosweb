package com.example.garaje.dto.estancia;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record UpdateEstanciaRequest(
        @NotBlank(message = "La matrícula es obligatoria")
        @Size(max = 20, message = "La matrícula no puede superar 20 caracteres")
        String matricula,

        @NotNull(message = "La hora de llegada es obligatoria")
        LocalDateTime horaLlegada,

        LocalDateTime horaSalida
) {
}
