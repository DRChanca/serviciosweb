package com.example.clinica.service;

import com.example.clinica.exception.DuplicateResourceException;
import com.example.clinica.exception.ResourceNotFoundException;
import com.example.clinica.model.Paciente;
import com.example.clinica.model.Rol;
import com.example.clinica.model.Usuario;
import com.example.clinica.repository.PacienteRepository;
import com.example.clinica.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class PacienteService {

    private final PacienteRepository pacienteRepository;
    private final UsuarioRepository usuarioRepository;

    public PacienteService(PacienteRepository pacienteRepository, UsuarioRepository usuarioRepository) {
        this.pacienteRepository = pacienteRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional
    public Paciente create(String nombre, Long usuarioId) {
        String nombreTrimmed = requireNombre(nombre);
        Usuario usuario = null;
        if (usuarioId != null) {
            usuario = loadUsuarioPaciente(usuarioId);
            if (pacienteRepository.existsByUsuarioId(usuarioId)) {
                throw new DuplicateResourceException(
                        "El usuario con id " + usuarioId + " ya está vinculado a otro paciente");
            }
        }
        return pacienteRepository.saveAndFlush(new Paciente(nombreTrimmed, usuario));
    }

    public Paciente findById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("El id del paciente es obligatorio");
        }
        return pacienteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No existe el paciente con id " + id));
    }

    public List<Paciente> findAll() {
        return pacienteRepository.findAll();
    }

    public Paciente findByUsuarioId(Long usuarioId) {
        if (usuarioId == null) {
            throw new IllegalArgumentException("El usuarioId es obligatorio");
        }
        return pacienteRepository.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe paciente vinculado al usuario con id " + usuarioId));
    }

    public List<Paciente> findByNombre(String nombre) {
        return pacienteRepository.findByNombreContainingIgnoreCase(requireNombre(nombre));
    }

    @Transactional
    public Paciente update(Long id, String nombre, Long usuarioId) {
        Paciente existente = findById(id);
        String nombreTrimmed = requireNombre(nombre);
        Usuario usuario = null;
        if (usuarioId != null) {
            usuario = loadUsuarioPaciente(usuarioId);
            pacienteRepository.findByUsuarioId(usuarioId).ifPresent(otro -> {
                if (!otro.getId().equals(id)) {
                    throw new DuplicateResourceException(
                            "El usuario con id " + usuarioId + " ya está vinculado a otro paciente");
                }
            });
        }
        existente.setNombre(nombreTrimmed);
        existente.setUsuario(usuario);
        return pacienteRepository.saveAndFlush(existente);
    }

    @Transactional
    public void delete(Long id) {
        Paciente existente = findById(id);
        pacienteRepository.delete(existente);
        pacienteRepository.flush();
    }

    private Usuario loadUsuarioPaciente(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("No existe el usuario con id " + usuarioId));
        if (usuario.getRol() != Rol.PACIENTE) {
            throw new IllegalArgumentException("El usuario con id " + usuarioId + " no tiene rol PACIENTE");
        }
        return usuario;
    }

    static String requireNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del paciente es obligatorio");
        }
        return nombre.trim();
    }
}
