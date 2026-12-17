package com.example.clinica.security;

import com.example.clinica.dto.EntityIds;
import com.example.clinica.exception.ResourceNotFoundException;
import com.example.clinica.model.Paciente;
import com.example.clinica.model.Profesional;
import com.example.clinica.model.Rol;
import com.example.clinica.repository.CitaRepository;
import com.example.clinica.repository.NominaRepository;
import com.example.clinica.repository.PacienteRepository;
import com.example.clinica.repository.ProfesionalRepository;
import com.example.clinica.repository.TratamientoRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Comprobaciones de propiedad usadas desde {@code @PreAuthorize} mediante el bean {@code @authz}.
 * Los métodos {@code is*Owner} devuelven {@code false} si el recurso no existe para no filtrar
 * la existencia de recursos ajenos (la respuesta será 403).
 */
@Component("authz")
@Transactional(readOnly = true)
public class ClinicaAuthorization {

    private final PacienteRepository pacienteRepository;
    private final ProfesionalRepository profesionalRepository;
    private final NominaRepository nominaRepository;
    private final CitaRepository citaRepository;
    private final TratamientoRepository tratamientoRepository;

    public ClinicaAuthorization(PacienteRepository pacienteRepository,
                                ProfesionalRepository profesionalRepository,
                                NominaRepository nominaRepository,
                                CitaRepository citaRepository,
                                TratamientoRepository tratamientoRepository) {
        this.pacienteRepository = pacienteRepository;
        this.profesionalRepository = profesionalRepository;
        this.nominaRepository = nominaRepository;
        this.citaRepository = citaRepository;
        this.tratamientoRepository = tratamientoRepository;
    }

    public Long requirePacienteId(JwtPrincipal principal) {
        requireValidPrincipal(principal);
        return pacienteRepository.findByUsuarioId(principal.userId())
                .map(Paciente::getId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un perfil de paciente asociado al usuario autenticado"));
    }

    public Long requireProfesionalId(JwtPrincipal principal) {
        requireValidPrincipal(principal);
        return profesionalRepository.findByUsuarioId(principal.userId())
                .map(Profesional::getId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un perfil de profesional asociado al usuario autenticado"));
    }

    public boolean isPacienteOwner(Long pacienteId, JwtPrincipal principal) {
        if (principal == null || pacienteId == null || principal.rol() != Rol.PACIENTE) {
            return false;
        }
        return pacienteRepository.findByUsuarioId(principal.userId())
                .map(p -> p.getId().equals(pacienteId))
                .orElse(false);
    }

    public boolean isProfesionalOwner(Long profesionalId, JwtPrincipal principal) {
        if (principal == null || profesionalId == null || !isProfesionalRol(principal.rol())) {
            return false;
        }
        return profesionalRepository.findByUsuarioId(principal.userId())
                .map(p -> p.getId().equals(profesionalId))
                .orElse(false);
    }

    public boolean isNominaOwner(Long nominaId, JwtPrincipal principal) {
        if (principal == null || nominaId == null || !isProfesionalRol(principal.rol())) {
            return false;
        }
        Optional<Profesional> prof = profesionalRepository.findByUsuarioId(principal.userId());
        if (prof.isEmpty()) {
            return false;
        }
        Long profesionalId = prof.get().getId();
        return nominaRepository.findById(nominaId)
                .map(nomina -> profesionalId.equals(EntityIds.of(nomina.getProfesional(), Profesional::getId)))
                .orElse(false);
    }

    public boolean isCitaOwner(Long citaId, JwtPrincipal principal) {
        if (principal == null || citaId == null || principal.rol() != Rol.PACIENTE) {
            return false;
        }
        Optional<Paciente> pac = pacienteRepository.findByUsuarioId(principal.userId());
        if (pac.isEmpty()) {
            return false;
        }
        Long pacienteId = pac.get().getId();
        return citaRepository.findById(citaId)
                .map(cita -> pacienteId.equals(EntityIds.of(cita.getPaciente(), Paciente::getId)))
                .orElse(false);
    }

    public boolean isTratamientoOwner(Long tratamientoId, JwtPrincipal principal) {
        if (principal == null || tratamientoId == null || principal.rol() != Rol.PACIENTE) {
            return false;
        }
        Optional<Paciente> pac = pacienteRepository.findByUsuarioId(principal.userId());
        if (pac.isEmpty()) {
            return false;
        }
        Long pacienteId = pac.get().getId();
        return tratamientoRepository.findById(tratamientoId)
                .map(t -> pacienteId.equals(EntityIds.of(t.getPaciente(), Paciente::getId)))
                .orElse(false);
    }

    private static void requireValidPrincipal(JwtPrincipal principal) {
        if (principal == null || principal.userId() == null) {
            throw new IllegalArgumentException("Usuario autenticado inválido");
        }
    }

    private static boolean isProfesionalRol(Rol rol) {
        return rol == Rol.MEDICO || rol == Rol.ENFERMERO;
    }
}
