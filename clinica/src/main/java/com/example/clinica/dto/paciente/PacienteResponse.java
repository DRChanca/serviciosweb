package com.example.clinica.dto.paciente;

import com.example.clinica.dto.EntityIds;
import com.example.clinica.model.Paciente;
import com.example.clinica.model.Usuario;

public record PacienteResponse(Long id, String nombre, Long usuarioId) {

    public static PacienteResponse from(Paciente entity) {
        return new PacienteResponse(
                entity.getId(),
                entity.getNombre(),
                EntityIds.of(entity.getUsuario(), Usuario::getId)
        );
    }
}
