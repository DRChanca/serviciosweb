package com.example.clinica.controller;

import com.example.clinica.dto.tratamiento.CreateTratamientoRequest;
import com.example.clinica.dto.tratamiento.TratamientoResponse;
import com.example.clinica.dto.tratamiento.UpdateTratamientoRequest;
import com.example.clinica.model.EstadoTratamiento;
import com.example.clinica.model.Rol;
import com.example.clinica.model.Tratamiento;
import com.example.clinica.security.ClinicaAuthorization;
import com.example.clinica.security.JwtPrincipal;
import com.example.clinica.service.TratamientoService;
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
@RequestMapping("/clinica/tratamiento")
public class TratamientoController {

    private final TratamientoService tratamientoService;
    private final ClinicaAuthorization authz;

    public TratamientoController(TratamientoService tratamientoService, ClinicaAuthorization authz) {
        this.tratamientoService = tratamientoService;
        this.authz = authz;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public TratamientoResponse create(@Valid @RequestBody CreateTratamientoRequest request,
                                      @AuthenticationPrincipal JwtPrincipal principal) {
        Long profesionalId = authz.requireProfesionalId(principal);
        return TratamientoResponse.from(tratamientoService.create(
                request.nombre(), profesionalId, request.pacienteId(), request.estado()));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public List<TratamientoResponse> findAll(@RequestParam(required = false) EstadoTratamiento estado,
                                             @AuthenticationPrincipal JwtPrincipal principal) {
        List<Tratamiento> tratamientos;
        if (principal.rol() == Rol.PACIENTE) {
            Long pacienteId = authz.requirePacienteId(principal);
            tratamientos = estado != null
                    ? tratamientoService.findByPacienteIdAndEstado(pacienteId, estado)
                    : tratamientoService.findByPacienteId(pacienteId);
        } else {
            tratamientos = estado != null
                    ? tratamientoService.findByEstado(estado)
                    : tratamientoService.findAll();
        }
        return toResponses(tratamientos);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO') or @authz.isTratamientoOwner(#id, principal)")
    public TratamientoResponse findById(@PathVariable Long id) {
        return TratamientoResponse.from(tratamientoService.findById(id));
    }

    @GetMapping("/paciente/{pacienteId}")
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO') or @authz.isPacienteOwner(#pacienteId, principal)")
    public List<TratamientoResponse> findByPaciente(@PathVariable Long pacienteId,
                                                    @RequestParam(required = false) EstadoTratamiento estado) {
        List<Tratamiento> tratamientos = estado != null
                ? tratamientoService.findByPacienteIdAndEstado(pacienteId, estado)
                : tratamientoService.findByPacienteId(pacienteId);
        return toResponses(tratamientos);
    }

    @GetMapping("/profesional/{profesionalId}")
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public List<TratamientoResponse> findByProfesional(@PathVariable Long profesionalId) {
        return toResponses(tratamientoService.findByProfesionalId(profesionalId));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public TratamientoResponse update(@PathVariable Long id,
                                      @Valid @RequestBody UpdateTratamientoRequest request,
                                      @AuthenticationPrincipal JwtPrincipal principal) {
        Long profesionalId = request.profesionalId() != null
                ? request.profesionalId()
                : authz.requireProfesionalId(principal);
        return TratamientoResponse.from(tratamientoService.update(
                id, request.nombre(), profesionalId, request.pacienteId(), request.estado()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MEDICO', 'ENFERMERO')")
    public void delete(@PathVariable Long id) {
        tratamientoService.delete(id);
    }

    private static List<TratamientoResponse> toResponses(List<Tratamiento> tratamientos) {
        return tratamientos.stream().map(TratamientoResponse::from).toList();
    }
}
