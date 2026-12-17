package com.example.clinica.dto.nomina;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record NominaRequest(
        @NotNull(message = "El dinero al mes es obligatorio")
        @DecimalMin(value = "0.00", message = "El dinero al mes no puede ser negativo")
        BigDecimal dineroAlMes,

        @NotNull(message = "El profesionalId es obligatorio")
        Long profesionalId
) {
}
