package com.example.logs.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record RegistroLogRequest(
        Instant fecha,
        @NotBlank @Size(max = 40) String servicio,
        @Size(max = 64) String correlationId,
        @NotBlank @Size(max = 10) String metodo,
        @NotBlank @Size(max = 500) String ruta,
        @NotNull @Min(100) @Max(599) Integer estado,
        @PositiveOrZero Long duracionMs,
        @Size(max = 100) String usuario,
        @Size(max = 40) String rol) {
}
