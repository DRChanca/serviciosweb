package com.example.clinica.dto.nomina;

import com.example.clinica.dto.EntityIds;
import com.example.clinica.model.Nomina;
import com.example.clinica.model.Profesional;

import java.math.BigDecimal;

public record NominaResponse(Long id, BigDecimal dineroAlMes, Long profesionalId) {

    public static NominaResponse from(Nomina entity) {
        return new NominaResponse(
                entity.getId(),
                entity.getDineroAlMes(),
                EntityIds.of(entity.getProfesional(), Profesional::getId)
        );
    }
}
