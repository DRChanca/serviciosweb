package com.example.clinica.controller;

import com.example.clinica.dto.paciente.PacienteRequest;
import com.example.clinica.dto.paciente.PacienteResponse;
import com.example.clinica.security.JwtPrincipal;
import com.example.clinica.service.PacienteService;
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

@RestController
@RequestMapping("/clinica/paciente")
public class PacienteController {

    private final PacienteService pacienteService;

    public PacienteController(PacienteService pacienteService) {
        this.pacienteService = pacienteService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public PacienteResponse create(@Valid @RequestBody PacienteRequest request) {
        return PacienteResponse.from(pacienteService.create(request.nombre(), request.usuarioId()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public List<PacienteResponse> findAll() {
        return pacienteService.findAll().stream().map(PacienteResponse::from).toList();
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('PACIENTE')")
    public PacienteResponse me(@AuthenticationPrincipal JwtPrincipal principal) {
        return PacienteResponse.from(pacienteService.findByUsuarioId(principal.userId()));
    }

    @GetMapping("/buscar")
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public List<PacienteResponse> findByNombre(@RequestParam String nombre) {
        return pacienteService.findByNombre(nombre).stream().map(PacienteResponse::from).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO') or @authz.isPacienteOwner(#id, principal)")
    public PacienteResponse findById(@PathVariable Long id) {
        return PacienteResponse.from(pacienteService.findById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public PacienteResponse update(@PathVariable Long id, @Valid @RequestBody PacienteRequest request) {
        return PacienteResponse.from(pacienteService.update(id, request.nombre(), request.usuarioId()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public void delete(@PathVariable Long id) {
        pacienteService.delete(id);
    }
}
