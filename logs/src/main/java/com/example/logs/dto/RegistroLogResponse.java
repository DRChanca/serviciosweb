package com.example.logs.dto;

import com.example.logs.model.RegistroLog;

import java.time.Instant;

public record RegistroLogResponse(
        Long id,
        Instant fecha,
        String servicio,
        String correlationId,
        String metodo,
        String ruta,
        Integer estado,
        Long duracionMs,
        String usuario,
        String rol) {

    public static RegistroLogResponse from(RegistroLog r) {
        return new RegistroLogResponse(r.getId(), r.getFecha(), r.getServicio(), r.getCorrelationId(),
                r.getMetodo(), r.getRuta(), r.getEstado(), r.getDuracionMs(), r.getUsuario(), r.getRol());
    }
}
