package com.example.clinica.dto.parking;

import java.time.LocalDateTime;

public record EstanciaParkingResponse(Long id, String matricula, LocalDateTime horaLlegada, LocalDateTime horaSalida) {
}
