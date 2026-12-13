package com.example.clinica.service;

import com.example.clinica.exception.ResourceNotFoundException;
import com.example.clinica.model.Cita;
import com.example.clinica.model.Paciente;
import com.example.clinica.model.Profesional;
import com.example.clinica.repository.CitaRepository;
import com.example.clinica.repository.PacienteRepository;
import com.example.clinica.repository.ProfesionalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class CitaService {

    private final CitaRepository citaRepository;
    private final ProfesionalRepository profesionalRepository;
    private final PacienteRepository pacienteRepository;

    public CitaService(CitaRepository citaRepository,
                       ProfesionalRepository profesionalRepository,
                       PacienteRepository pacienteRepository) {
        this.citaRepository = citaRepository;
        this.profesionalRepository = profesionalRepository;
        this.pacienteRepository = pacienteRepository;
    }

    @Transactional
    public Cita create(Long profesionalId, Long pacienteId, LocalDateTime fecha) {
        requireDatos(profesionalId, pacienteId, fecha);
        Profesional profesional = loadProfesional(profesionalId);
        Paciente paciente = loadPaciente(pacienteId);
        return citaRepository.saveAndFlush(new Cita(profesional, paciente, fecha));
    }

    public Cita findById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("El id de la cita es obligatorio");
        }
        return citaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No existe la cita con id " + id));
    }

    public List<Cita> findAll() {
        return citaRepository.findAll();
    }

    public List<Cita> findByPacienteId(Long pacienteId) {
        requirePacienteId(pacienteId);
        return citaRepository.findByPacienteIdOrderByFechaAsc(pacienteId);
    }

    public List<Cita> findByProfesionalId(Long profesionalId) {
        requireProfesionalId(profesionalId);
        return citaRepository.findByProfesionalIdOrderByFechaAsc(profesionalId);
    }

    public List<Cita> findByProfesionalIdAndFechaBetween(Long profesionalId, LocalDateTime desde, LocalDateTime hasta) {
        requireProfesionalId(profesionalId);
        if (desde == null) {
            throw new IllegalArgumentException("La fecha 'desde' es obligatoria");
        }
        if (hasta == null) {
            throw new IllegalArgumentException("La fecha 'hasta' es obligatoria");
        }
        if (hasta.isBefore(desde)) {
            throw new IllegalArgumentException("La fecha 'hasta' no puede ser anterior a 'desde'");
        }
        return citaRepository.findByProfesionalIdAndFechaBetweenOrderByFechaAsc(profesionalId, desde, hasta);
    }

    @Transactional
    public Cita update(Long id, Long profesionalId, Long pacienteId, LocalDateTime fecha) {
        Cita existente = findById(id);
        requireDatos(profesionalId, pacienteId, fecha);
        Profesional profesional = loadProfesional(profesionalId);
        Paciente paciente = loadPaciente(pacienteId);
        existente.setProfesional(profesional);
        existente.setPaciente(paciente);
        existente.setFecha(fecha);
        return citaRepository.saveAndFlush(existente);
    }

    @Transactional
    public void delete(Long id) {
        Cita existente = findById(id);
        citaRepository.delete(existente);
        citaRepository.flush();
    }

    private Profesional loadProfesional(Long profesionalId) {
        return profesionalRepository.findById(profesionalId)
                .orElseThrow(() -> new ResourceNotFoundException("No existe el profesional con id " + profesionalId));
    }

    private Paciente loadPaciente(Long pacienteId) {
        return pacienteRepository.findById(pacienteId)
                .orElseThrow(() -> new ResourceNotFoundException("No existe el paciente con id " + pacienteId));
    }

    private static void requireDatos(Long profesionalId, Long pacienteId, LocalDateTime fecha) {
        requireProfesionalId(profesionalId);
        requirePacienteId(pacienteId);
        if (fecha == null) {
            throw new IllegalArgumentException("La fecha de la cita es obligatoria");
        }
    }

    private static void requireProfesionalId(Long profesionalId) {
        if (profesionalId == null) {
            throw new IllegalArgumentException("El profesionalId es obligatorio");
        }
    }

    private static void requirePacienteId(Long pacienteId) {
        if (pacienteId == null) {
            throw new IllegalArgumentException("El pacienteId es obligatorio");
        }
    }
}
