package com.example.clinica.controller;

import com.example.clinica.dto.cita.CitaResponse;
import com.example.clinica.dto.cita.CreateCitaRequest;
import com.example.clinica.dto.cita.UpdateCitaRequest;
import com.example.clinica.model.Cita;
import com.example.clinica.model.Rol;
import com.example.clinica.security.ClinicaAuthorization;
import com.example.clinica.security.JwtPrincipal;
import com.example.clinica.service.CitaService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/clinica/cita")
public class CitaController {

    private final CitaService citaService;
    private final ClinicaAuthorization authz;

    public CitaController(CitaService citaService, ClinicaAuthorization authz) {
        this.citaService = citaService;
        this.authz = authz;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('PACIENTE')")
    public CitaResponse create(@Valid @RequestBody CreateCitaRequest request,
                               @AuthenticationPrincipal JwtPrincipal principal) {
        Long pacienteId = authz.requirePacienteId(principal);
        return CitaResponse.from(citaService.create(request.profesionalId(), pacienteId, request.fecha()));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public List<CitaResponse> findAll(@AuthenticationPrincipal JwtPrincipal principal) {
        if (principal.rol() == Rol.PACIENTE) {
            return toResponses(citaService.findByPacienteId(authz.requirePacienteId(principal)));
        }
        return toResponses(citaService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO') or @authz.isCitaOwner(#id, principal)")
    public CitaResponse findById(@PathVariable Long id) {
        return CitaResponse.from(citaService.findById(id));
    }

    @GetMapping("/paciente/{pacienteId}")
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO') or @authz.isPacienteOwner(#pacienteId, principal)")
    public List<CitaResponse> findByPaciente(@PathVariable Long pacienteId) {
        return toResponses(citaService.findByPacienteId(pacienteId));
    }

    @GetMapping("/profesional/{profesionalId}")
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public List<CitaResponse> findByProfesional(
            @PathVariable Long profesionalId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime hasta) {
        if (desde == null && hasta == null) {
            return toResponses(citaService.findByProfesionalId(profesionalId));
        }
        if (desde == null || hasta == null) {
            throw new IllegalArgumentException("Los parámetros 'desde' y 'hasta' deben indicarse juntos");
        }
        return toResponses(citaService.findByProfesionalIdAndFechaBetween(profesionalId, desde, hasta));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO') or @authz.isCitaOwner(#id, principal)")
    public CitaResponse update(@PathVariable Long id,
                               @Valid @RequestBody UpdateCitaRequest request,
                               @AuthenticationPrincipal JwtPrincipal principal) {
        Long pacienteId = principal.rol() == Rol.PACIENTE
                ? authz.requirePacienteId(principal)
                : request.pacienteId();
        return CitaResponse.from(citaService.update(id, request.profesionalId(), pacienteId, request.fecha()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO') or @authz.isCitaOwner(#id, principal)")
    public void delete(@PathVariable Long id) {
        citaService.delete(id);
    }

    private static List<CitaResponse> toResponses(List<Cita> citas) {
        return citas.stream().map(CitaResponse::from).toList();
    }
}
