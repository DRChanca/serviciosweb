package com.example.garaje.repository;

import com.example.garaje.model.MatriculaRegistrada;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MatriculaRegistradaRepository extends JpaRepository<MatriculaRegistrada, Long> {

    Optional<MatriculaRegistrada> findByMatriculaIgnoreCase(String matricula);

    boolean existsByMatriculaIgnoreCase(String matricula);

    List<MatriculaRegistrada> findByProfesionalId(Long profesionalId);

    long countByProfesionalId(Long profesionalId);

    Optional<MatriculaRegistrada> findByMatriculaIgnoreCaseAndProfesionalId(String matricula, Long profesionalId);
}
