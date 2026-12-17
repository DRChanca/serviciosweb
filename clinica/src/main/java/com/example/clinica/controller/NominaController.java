package com.example.clinica.controller;

import com.example.clinica.dto.nomina.NominaRequest;
import com.example.clinica.dto.nomina.NominaResponse;
import com.example.clinica.model.Nomina;
import com.example.clinica.model.Rol;
import com.example.clinica.security.ClinicaAuthorization;
import com.example.clinica.security.JwtPrincipal;
import com.example.clinica.service.NominaService;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/clinica/nomina")
public class NominaController {

    private final NominaService nominaService;
    private final ClinicaAuthorization authz;

    public NominaController(NominaService nominaService, ClinicaAuthorization authz) {
        this.nominaService = nominaService;
        this.authz = authz;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('MEDICO')")
    public NominaResponse create(@Valid @RequestBody NominaRequest request) {
        return NominaResponse.from(nominaService.create(request.dineroAlMes(), request.profesionalId()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public List<NominaResponse> findAll(@AuthenticationPrincipal JwtPrincipal principal) {
        if (principal.rol() == Rol.MEDICO) {
            return toResponses(nominaService.findAll());
        }
        Long profesionalId = authz.requireProfesionalId(principal);
        return toResponses(nominaService.findByProfesionalId(profesionalId));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('MEDICO') or @authz.isNominaOwner(#id, principal)")
    public NominaResponse findById(@PathVariable Long id) {
        return NominaResponse.from(nominaService.findById(id));
    }

    @GetMapping("/profesional/{profesionalId}")
    @PreAuthorize("hasRole('MEDICO') or @authz.isProfesionalOwner(#profesionalId, principal)")
    public List<NominaResponse> findByProfesionalId(@PathVariable Long profesionalId) {
        return toResponses(nominaService.findByProfesionalId(profesionalId));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('MEDICO')")
    public NominaResponse update(@PathVariable Long id, @Valid @RequestBody NominaRequest request) {
        return NominaResponse.from(nominaService.update(id, request.dineroAlMes(), request.profesionalId()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('MEDICO')")
    public void delete(@PathVariable Long id) {
        nominaService.delete(id);
    }

    private static List<NominaResponse> toResponses(List<Nomina> nominas) {
        return nominas.stream().map(NominaResponse::from).toList();
    }
}
