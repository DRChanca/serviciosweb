package com.example.garaje.dto.matricula;

import com.example.garaje.model.MatriculaRegistrada;

public record MatriculaRegistradaResponse(Long id, String matricula, Long profesionalId) {

    public static MatriculaRegistradaResponse from(MatriculaRegistrada entity) {
        return new MatriculaRegistradaResponse(entity.getId(), entity.getMatricula(), entity.getProfesionalId());
    }
}
