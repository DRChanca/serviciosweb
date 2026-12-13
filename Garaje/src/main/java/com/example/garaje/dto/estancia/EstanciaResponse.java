package com.example.garaje.dto.estancia;

import com.example.garaje.model.Estancia;

import java.time.LocalDateTime;

public record EstanciaResponse(Long id, String matricula, LocalDateTime horaLlegada, LocalDateTime horaSalida) {

    public static EstanciaResponse from(Estancia entity) {
        return new EstanciaResponse(entity.getId(), entity.getMatricula(),
                entity.getHoraLlegada(), entity.getHoraSalida());
    }
}
