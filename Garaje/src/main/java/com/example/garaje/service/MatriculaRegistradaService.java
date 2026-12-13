package com.example.garaje.service;

import com.example.garaje.exception.DuplicateResourceException;
import com.example.garaje.exception.ResourceNotFoundException;
import com.example.garaje.model.MatriculaRegistrada;
import com.example.garaje.repository.MatriculaRegistradaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class MatriculaRegistradaService {

    private final MatriculaRegistradaRepository matriculaRegistradaRepository;

    public MatriculaRegistradaService(MatriculaRegistradaRepository matriculaRegistradaRepository) {
        this.matriculaRegistradaRepository = matriculaRegistradaRepository;
    }

    @Transactional
    public MatriculaRegistrada create(String matricula, Long profesionalId) {
        String norm = requireMatricula(matricula);
        requireProfesionalId(profesionalId);
        if (matriculaRegistradaRepository.existsByMatriculaIgnoreCase(norm)) {
            throw new DuplicateResourceException("La matrícula " + norm + " ya está registrada");
        }
        return matriculaRegistradaRepository.saveAndFlush(new MatriculaRegistrada(norm, profesionalId));
    }

    public MatriculaRegistrada findById(Long id) {
        return matriculaRegistradaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No existe la matrícula registrada con id " + id));
    }

    public List<MatriculaRegistrada> findAll() {
        return matriculaRegistradaRepository.findAll();
    }

    public List<MatriculaRegistrada> findByProfesionalId(Long profesionalId) {
        requireProfesionalId(profesionalId);
        return matriculaRegistradaRepository.findByProfesionalId(profesionalId);
    }

    public long countByProfesionalId(Long profesionalId) {
        requireProfesionalId(profesionalId);
        return matriculaRegistradaRepository.countByProfesionalId(profesionalId);
    }

    @Transactional
    public MatriculaRegistrada update(Long id, String matricula, Long profesionalId) {
        MatriculaRegistrada existente = findById(id);
        String norm = requireMatricula(matricula);
        requireProfesionalId(profesionalId);
        if (!norm.equals(existente.getMatricula())
                && matriculaRegistradaRepository.existsByMatriculaIgnoreCase(norm)) {
            throw new DuplicateResourceException("La matrícula " + norm + " ya está registrada");
        }
        existente.setMatricula(norm);
        existente.setProfesionalId(profesionalId);
        return matriculaRegistradaRepository.saveAndFlush(existente);
    }

    @Transactional
    public void delete(Long id) {
        MatriculaRegistrada existente = findById(id);
        matriculaRegistradaRepository.delete(existente);
        matriculaRegistradaRepository.flush();
    }

    static String requireMatricula(String matricula) {
        if (matricula == null || matricula.isBlank()) {
            throw new IllegalArgumentException("La matrícula es obligatoria");
        }
        return MatriculaRegistrada.normalizeMatricula(matricula);
    }

    static void requireProfesionalId(Long profesionalId) {
        if (profesionalId == null) {
            throw new IllegalArgumentException("El profesionalId es obligatorio");
        }
    }
}
