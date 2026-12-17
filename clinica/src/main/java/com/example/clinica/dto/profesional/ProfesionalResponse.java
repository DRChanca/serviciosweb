package com.example.clinica.dto.profesional;

import com.example.clinica.dto.EntityIds;
import com.example.clinica.model.Medico;
import com.example.clinica.model.Profesional;
import com.example.clinica.model.Usuario;
import org.hibernate.Hibernate;

public record ProfesionalResponse(
        Long id,
        String tipo,
        String nombre,
        String numeroRegistro,
        int maxCoches,
        Long usuarioId
) {
    public static ProfesionalResponse from(Profesional entity) {
        Profesional real = (Profesional) Hibernate.unproxy(entity);
        String tipo = real instanceof Medico ? "MEDICO" : "ENFERMERO";
        String numeroRegistro = real instanceof Medico medico ? medico.getNumeroRegistro() : null;
        return new ProfesionalResponse(
                real.getId(),
                tipo,
                real.getNombre(),
                numeroRegistro,
                real.getMaxCoches(),
                EntityIds.of(real.getUsuario(), Usuario::getId)
        );
    }
}
