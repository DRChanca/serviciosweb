package com.example.clinica.dto.tratamiento;

import com.example.clinica.dto.EntityIds;
import com.example.clinica.model.EstadoTratamiento;
import com.example.clinica.model.Paciente;
import com.example.clinica.model.Profesional;
import com.example.clinica.model.Tratamiento;

public record TratamientoResponse(
        Long id,
        String nombre,
        Long profesionalId,
        Long pacienteId,
        EstadoTratamiento estado
) {
    public static TratamientoResponse from(Tratamiento entity) {
        return new TratamientoResponse(
                entity.getId(),
                entity.getNombre(),
                EntityIds.of(entity.getProfesional(), Profesional::getId),
                EntityIds.of(entity.getPaciente(), Paciente::getId),
                entity.getEstado()
        );
    }
}
