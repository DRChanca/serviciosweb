package com.example.garaje.dto.estancia;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * Alta de una estancia. Si {@code horaLlegada} es nula se usa la hora actual; si {@code horaSalida}
 * es nula se registra una entrada activa en el parking.
 */
public record CreateEstanciaRequest(
        @NotBlank(message = "La matrícula es obligatoria")
        @Size(max = 20, message = "La matrícula no puede superar 20 caracteres")
        String matricula,

        LocalDateTime horaLlegada,

        LocalDateTime horaSalida
) {
}
