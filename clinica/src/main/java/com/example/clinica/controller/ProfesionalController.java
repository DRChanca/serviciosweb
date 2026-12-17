package com.example.clinica.controller;

import com.example.clinica.dto.parking.EstanciaParkingResponse;
import com.example.clinica.dto.parking.MatriculaParkingResponse;
import com.example.clinica.dto.profesional.AddCocheRequest;
import com.example.clinica.dto.profesional.CreateEnfermeroRequest;
import com.example.clinica.dto.profesional.CreateMedicoRequest;
import com.example.clinica.dto.profesional.ProfesionalResponse;
import com.example.clinica.dto.profesional.UpdateProfesionalRequest;
import com.example.clinica.security.ClinicaAuthorization;
import com.example.clinica.security.JwtPrincipal;
import com.example.clinica.service.ProfesionalService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CRUD de profesionales (médicos y enfermeros) y gestión de los coches del profesional autenticado.
 * El subrecurso {@code /coche} resuelve siempre el profesional a partir del JWT, nunca de la URL.
 */
@RestController
@RequestMapping("/clinica/profesional")
public class ProfesionalController {

    private final ProfesionalService profesionalService;
    private final ClinicaAuthorization authz;

    public ProfesionalController(ProfesionalService profesionalService, ClinicaAuthorization authz) {
        this.profesionalService = profesionalService;
        this.authz = authz;
    }

    // ---------- CRUD profesionales ----------

    @PostMapping("/medico")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public ProfesionalResponse createMedico(@Valid @RequestBody CreateMedicoRequest request) {
        return ProfesionalResponse.from(
                profesionalService.createMedico(request.nombre(), request.numeroRegistro(), request.usuarioId()));
    }

    @PostMapping("/enfermero")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public ProfesionalResponse createEnfermero(@Valid @RequestBody CreateEnfermeroRequest request) {
        return ProfesionalResponse.from(profesionalService.createEnfermero(request.nombre(), request.usuarioId()));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public List<ProfesionalResponse> findAll() {
        return profesionalService.findAll().stream().map(ProfesionalResponse::from).toList();
    }

    @GetMapping("/medico")
    @PreAuthorize("isAuthenticated()")
    public List<ProfesionalResponse> findAllMedicos() {
        return profesionalService.findAllMedicos().stream().map(ProfesionalResponse::from).toList();
    }

    @GetMapping("/enfermero")
    @PreAuthorize("isAuthenticated()")
    public List<ProfesionalResponse> findAllEnfermeros() {
        return profesionalService.findAllEnfermeros().stream().map(ProfesionalResponse::from).toList();
    }

    @GetMapping("/buscar")
    @PreAuthorize("isAuthenticated()")
    public List<ProfesionalResponse> findByNombre(@RequestParam String nombre) {
        return profesionalService.findByNombre(nombre).stream().map(ProfesionalResponse::from).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ProfesionalResponse findById(@PathVariable Long id) {
        return ProfesionalResponse.from(profesionalService.findById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public ProfesionalResponse update(@PathVariable Long id, @Valid @RequestBody UpdateProfesionalRequest request) {
        return ProfesionalResponse.from(
                profesionalService.update(id, request.nombre(), request.numeroRegistro(), request.usuarioId()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public void delete(@PathVariable Long id) {
        profesionalService.delete(id);
    }

    // ---------- coches del profesional autenticado ----------

    @PostMapping("/coche")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public MatriculaParkingResponse anadirCoche(@Valid @RequestBody AddCocheRequest request,
                                                @AuthenticationPrincipal JwtPrincipal principal) {
        return profesionalService.anadirCoche(authz.requireProfesionalId(principal), request.matricula());
    }

    @GetMapping("/coche")
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public List<MatriculaParkingResponse> obtenerCoches(@AuthenticationPrincipal JwtPrincipal principal) {
        return profesionalService.obtenerCoches(authz.requireProfesionalId(principal));
    }

    @DeleteMapping("/coche/{matricula}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public void eliminarCoche(@PathVariable String matricula, @AuthenticationPrincipal JwtPrincipal principal) {
        profesionalService.eliminarCoche(authz.requireProfesionalId(principal), matricula);
    }

    @GetMapping("/coche/dentro")
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public List<EstanciaParkingResponse> obtenerCochesDentro(@AuthenticationPrincipal JwtPrincipal principal) {
        return profesionalService.obtenerCochesDentro(authz.requireProfesionalId(principal));
    }

    @GetMapping("/coche/historial")
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public List<EstanciaParkingResponse> obtenerHistorial(@AuthenticationPrincipal JwtPrincipal principal) {
        return profesionalService.obtenerHistorial(authz.requireProfesionalId(principal));
    }
}
