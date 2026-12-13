package com.example.clinica.dto.parking;

/** Matrícula registrada en el servicio de parking (Garaje), tal como la devuelve {@code /matricula}. */
public record MatriculaParkingResponse(Long id, String matricula, Long profesionalId) {
}
