package com.example.clinica.dto.cita;

import com.example.clinica.dto.EntityIds;
import com.example.clinica.model.Cita;
import com.example.clinica.model.Paciente;
import com.example.clinica.model.Profesional;

import java.time.LocalDateTime;

public record CitaResponse(Long id, Long profesionalId, Long pacienteId, LocalDateTime fecha) {

    public static CitaResponse from(Cita entity) {
        return new CitaResponse(
                entity.getId(),
                EntityIds.of(entity.getProfesional(), Profesional::getId),
                EntityIds.of(entity.getPaciente(), Paciente::getId),
                entity.getFecha()
        );
    }
}
