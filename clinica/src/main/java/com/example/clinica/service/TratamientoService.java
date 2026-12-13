package com.example.clinica.service;

import com.example.clinica.exception.ResourceNotFoundException;
import com.example.clinica.model.EstadoTratamiento;
import com.example.clinica.model.Paciente;
import com.example.clinica.model.Profesional;
import com.example.clinica.model.Tratamiento;
import com.example.clinica.repository.PacienteRepository;
import com.example.clinica.repository.ProfesionalRepository;
import com.example.clinica.repository.TratamientoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class TratamientoService {

    private final TratamientoRepository tratamientoRepository;
    private final ProfesionalRepository profesionalRepository;
    private final PacienteRepository pacienteRepository;

    public TratamientoService(TratamientoRepository tratamientoRepository,
                              ProfesionalRepository profesionalRepository,
                              PacienteRepository pacienteRepository) {
        this.tratamientoRepository = tratamientoRepository;
        this.profesionalRepository = profesionalRepository;
        this.pacienteRepository = pacienteRepository;
    }

    @Transactional
    public Tratamiento create(String nombre, Long profesionalId, Long pacienteId, EstadoTratamiento estado) {
        String nombreTrimmed = requireNombre(nombre);
        requireProfesionalId(profesionalId);
        requirePacienteId(pacienteId);
        Profesional profesional = loadProfesional(profesionalId);
        Paciente paciente = loadPaciente(pacienteId);

        Tratamiento tratamiento = new Tratamiento(nombreTrimmed, profesional, paciente);
        if (estado != null) {
            tratamiento.setEstado(estado);
        }
        return tratamientoRepository.saveAndFlush(tratamiento);
    }

    public Tratamiento findById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("El id del tratamiento es obligatorio");
        }
        return tratamientoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No existe el tratamiento con id " + id));
    }

    public List<Tratamiento> findAll() {
        return tratamientoRepository.findAll();
    }

    public List<Tratamiento> findByPacienteId(Long pacienteId) {
        requirePacienteId(pacienteId);
        return tratamientoRepository.findByPacienteId(pacienteId);
    }

    public List<Tratamiento> findByProfesionalId(Long profesionalId) {
        requireProfesionalId(profesionalId);
        return tratamientoRepository.findByProfesionalId(profesionalId);
    }

    public List<Tratamiento> findByEstado(EstadoTratamiento estado) {
        requireEstado(estado);
        return tratamientoRepository.findByEstado(estado);
    }

    public List<Tratamiento> findByPacienteIdAndEstado(Long pacienteId, EstadoTratamiento estado) {
        requirePacienteId(pacienteId);
        requireEstado(estado);
        return tratamientoRepository.findByPacienteIdAndEstado(pacienteId, estado);
    }

    @Transactional
    public Tratamiento update(Long id, String nombre, Long profesionalId, Long pacienteId, EstadoTratamiento estado) {
        Tratamiento existente = findById(id);
        String nombreTrimmed = requireNombre(nombre);
        requireProfesionalId(profesionalId);
        requirePacienteId(pacienteId);
        requireEstado(estado);
        Profesional profesional = loadProfesional(profesionalId);
        Paciente paciente = loadPaciente(pacienteId);

        existente.setNombre(nombreTrimmed);
        existente.setProfesional(profesional);
        existente.setPaciente(paciente);
        existente.setEstado(estado);
        return tratamientoRepository.saveAndFlush(existente);
    }

    @Transactional
    public void delete(Long id) {
        Tratamiento existente = findById(id);
        tratamientoRepository.delete(existente);
        tratamientoRepository.flush();
    }

    private Profesional loadProfesional(Long profesionalId) {
        return profesionalRepository.findById(profesionalId)
                .orElseThrow(() -> new ResourceNotFoundException("No existe el profesional con id " + profesionalId));
    }

    private Paciente loadPaciente(Long pacienteId) {
        return pacienteRepository.findById(pacienteId)
                .orElseThrow(() -> new ResourceNotFoundException("No existe el paciente con id " + pacienteId));
    }

    static String requireNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del tratamiento es obligatorio");
        }
        return nombre.trim();
    }

    static void requireProfesionalId(Long profesionalId) {
        if (profesionalId == null) {
            throw new IllegalArgumentException("El profesionalId es obligatorio");
        }
    }

    static void requirePacienteId(Long pacienteId) {
        if (pacienteId == null) {
            throw new IllegalArgumentException("El pacienteId es obligatorio");
        }
    }

    static void requireEstado(EstadoTratamiento estado) {
        if (estado == null) {
            throw new IllegalArgumentException("El estado del tratamiento es obligatorio");
        }
    }
}
