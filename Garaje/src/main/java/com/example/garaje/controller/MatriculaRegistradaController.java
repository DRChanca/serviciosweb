package com.example.garaje.controller;

import com.example.garaje.dto.matricula.MatriculaRegistradaRequest;
import com.example.garaje.dto.matricula.MatriculaRegistradaResponse;
import com.example.garaje.dto.matricula.ProfesionalCountResponse;
import com.example.garaje.service.MatriculaRegistradaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/parking/matricula")
public class MatriculaRegistradaController {

    private final MatriculaRegistradaService matriculaRegistradaService;

    public MatriculaRegistradaController(MatriculaRegistradaService matriculaRegistradaService) {
        this.matriculaRegistradaService = matriculaRegistradaService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MatriculaRegistradaResponse create(@Valid @RequestBody MatriculaRegistradaRequest request) {
        return MatriculaRegistradaResponse.from(
                matriculaRegistradaService.create(request.matricula(), request.profesionalId()));
    }

    @GetMapping
    public List<MatriculaRegistradaResponse> findAll() {
        return matriculaRegistradaService.findAll().stream()
                .map(MatriculaRegistradaResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public MatriculaRegistradaResponse findById(@PathVariable Long id) {
        return MatriculaRegistradaResponse.from(matriculaRegistradaService.findById(id));
    }

    @GetMapping("/profesional/{profesionalId}")
    public List<MatriculaRegistradaResponse> findByProfesionalId(@PathVariable Long profesionalId) {
        return matriculaRegistradaService.findByProfesionalId(profesionalId).stream()
                .map(MatriculaRegistradaResponse::from)
                .toList();
    }

    @GetMapping("/profesional/{profesionalId}/count")
    public ProfesionalCountResponse countByProfesionalId(@PathVariable Long profesionalId) {
        long count = matriculaRegistradaService.countByProfesionalId(profesionalId);
        return new ProfesionalCountResponse(profesionalId, count);
    }

    @PutMapping("/{id}")
    public MatriculaRegistradaResponse update(@PathVariable Long id,
                                              @Valid @RequestBody MatriculaRegistradaRequest request) {
        return MatriculaRegistradaResponse.from(
                matriculaRegistradaService.update(id, request.matricula(), request.profesionalId()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        matriculaRegistradaService.delete(id);
    }
}
