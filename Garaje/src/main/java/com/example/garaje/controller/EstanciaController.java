package com.example.garaje.controller;

import com.example.garaje.dto.estancia.CreateEstanciaRequest;
import com.example.garaje.dto.estancia.EstanciaResponse;
import com.example.garaje.dto.estancia.SalidaEstanciaRequest;
import com.example.garaje.dto.estancia.UpdateEstanciaRequest;
import com.example.garaje.model.Estancia;
import com.example.garaje.service.EstanciaService;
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

/**
 * Las rutas literales ({@code /dentro}, {@code /sale}, {@code /historial/...}) son más específicas
 * que {@code /{id}}, por lo que Spring MVC las prioriza sin ambigüedad.
 */
@RestController
@RequestMapping("/parking/estancia")
public class EstanciaController {

    private final EstanciaService estanciaService;

    public EstanciaController(EstanciaService estanciaService) {
        this.estanciaService = estanciaService;
    }

    // ---------- CRUD ----------

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EstanciaResponse create(@Valid @RequestBody CreateEstanciaRequest request) {
        return EstanciaResponse.from(
                estanciaService.create(request.matricula(), request.horaLlegada(), request.horaSalida()));
    }

    @GetMapping
    public List<EstanciaResponse> findAll() {
        return toResponses(estanciaService.findAll());
    }

    @GetMapping("/{id}")
    public EstanciaResponse findById(@PathVariable Long id) {
        return EstanciaResponse.from(estanciaService.findById(id));
    }

    @PutMapping("/{id}")
    public EstanciaResponse update(@PathVariable Long id, @Valid @RequestBody UpdateEstanciaRequest request) {
        return EstanciaResponse.from(estanciaService.update(
                id, request.matricula(), request.horaLlegada(), request.horaSalida()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        estanciaService.delete(id);
    }

    // ---------- Dominio ----------

    @GetMapping("/dentro")
    public List<EstanciaResponse> cochesDentro() {
        return toResponses(estanciaService.obtenerCochesDentro());
    }

    @GetMapping("/dentro/{profesionalId}")
    public List<EstanciaResponse> cochesDentroDeProfesional(@PathVariable Long profesionalId) {
        return toResponses(estanciaService.obtenerCochesDentro(profesionalId));
    }

    @PostMapping("/sale")
    public EstanciaResponse sale(@Valid @RequestBody SalidaEstanciaRequest request) {
        return EstanciaResponse.from(estanciaService.sale(request.matricula()));
    }

    @GetMapping("/historial/{profesionalId}")
    public List<EstanciaResponse> historial(@PathVariable Long profesionalId) {
        return toResponses(estanciaService.historialCochesPorProfesional(profesionalId));
    }

    private static List<EstanciaResponse> toResponses(List<Estancia> estancias) {
        return estancias.stream().map(EstanciaResponse::from).toList();
    }
}
