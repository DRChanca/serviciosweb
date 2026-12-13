package com.example.clinica.dto.parking;

import java.time.LocalDateTime;

/** Estancia de un coche en el parking (Garaje); {@code horaSalida} es {@code null} si el coche sigue dentro. */
public record EstanciaParkingResponse(Long id, String matricula, LocalDateTime horaLlegada, LocalDateTime horaSalida) {
}
