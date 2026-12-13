package com.example.clinica.service;

import com.example.clinica.client.ParkingClient;
import com.example.clinica.dto.parking.EstanciaParkingResponse;
import com.example.clinica.dto.parking.MatriculaParkingResponse;
import com.example.clinica.exception.DuplicateResourceException;
import com.example.clinica.exception.LimiteCochesExcedidoException;
import com.example.clinica.exception.ResourceNotFoundException;
import com.example.clinica.model.Enfermero;
import com.example.clinica.model.Medico;
import com.example.clinica.model.Profesional;
import com.example.clinica.model.Rol;
import com.example.clinica.model.Usuario;
import com.example.clinica.repository.EnfermeroRepository;
import com.example.clinica.repository.MedicoRepository;
import com.example.clinica.repository.ProfesionalRepository;
import com.example.clinica.repository.UsuarioRepository;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * CRUD de profesionales ({@link Medico} y {@link Enfermero}). Valida los datos de entrada, la unicidad del
 * número de registro de los médicos y la vinculación opcional 1:1 con un {@link Usuario} del rol adecuado.
 * Gestiona también los coches del profesional delegando en el servicio de parking (Garaje) vía {@link ParkingClient},
 * aplicando el cupo polimórfico {@link Profesional#puedeMeterMasCoches(int)}.
 */
@Service
@Transactional(readOnly = true)
public class ProfesionalService {

    private final ProfesionalRepository profesionalRepository;
    private final MedicoRepository medicoRepository;
    private final EnfermeroRepository enfermeroRepository;
    private final UsuarioRepository usuarioRepository;
    private final ParkingClient parkingClient;

    public ProfesionalService(ProfesionalRepository profesionalRepository,
                              MedicoRepository medicoRepository,

                              EnfermeroRepository enfermeroRepository,
                              UsuarioRepository usuarioRepository,
                              ParkingClient parkingClient) {
        this.profesionalRepository = profesionalRepository;
        this.medicoRepository = medicoRepository;
        this.enfermeroRepository = enfermeroRepository;
        this.usuarioRepository = usuarioRepository;
        this.parkingClient = parkingClient;
    }

    // ---------- create ----------

    @Transactional
    public Medico createMedico(String nombre, String numeroRegistro, Long usuarioId) {
        String nombreTrimmed = requireText(nombre, "nombre del profesional");
        String numeroTrimmed = requireText(numeroRegistro, "número de registro");
        if (medicoRepository.existsByNumeroRegistro(numeroTrimmed)) {
            throw new DuplicateResourceException("Ya existe un médico con número de registro " + numeroTrimmed);
        }
        Usuario usuario = null;
        if (usuarioId != null) {
            usuario = loadUsuarioConRol(usuarioId, Rol.MEDICO);
            if (profesionalRepository.existsByUsuarioId(usuarioId)) {
                throw usuarioYaVinculado(usuarioId);
            }
        }
        return medicoRepository.saveAndFlush(new Medico(nombreTrimmed, usuario, numeroTrimmed));
    }

    @Transactional
    public Enfermero createEnfermero(String nombre, Long usuarioId) {
        String nombreTrimmed = requireText(nombre, "nombre del profesional");
        Usuario usuario = null;
        if (usuarioId != null) {
            usuario = loadUsuarioConRol(usuarioId, Rol.ENFERMERO);
            if (profesionalRepository.existsByUsuarioId(usuarioId)) {
                throw usuarioYaVinculado(usuarioId);
            }
        }
        return enfermeroRepository.saveAndFlush(new Enfermero(nombreTrimmed, usuario));
    }

    // ---------- lecturas ----------

    public Profesional findById(Long id) {
        requireId(id, "id");
        Profesional profesional = profesionalRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No existe el profesional con id " + id));
        return (Profesional) Hibernate.unproxy(profesional);
    }

    public List<Profesional> findAll() {
        return profesionalRepository.findAll();
    }

    public List<Medico> findAllMedicos() {
        return medicoRepository.findAll();
    }

    public List<Enfermero> findAllEnfermeros() {
        return enfermeroRepository.findAll();
    }

    public Profesional findByUsuarioId(Long usuarioId) {
        requireId(usuarioId, "usuarioId");
        Profesional profesional = profesionalRepository.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe ningún profesional vinculado al usuario con id " + usuarioId));
        return (Profesional) Hibernate.unproxy(profesional);
    }

    public List<Profesional> findByNombre(String nombre) {
        return profesionalRepository.findByNombreContainingIgnoreCase(requireText(nombre, "nombre"));
    }

    // ---------- update ----------

    @Transactional
    public Medico updateMedico(Long id, String nombre, String numeroRegistro, Long usuarioId) {
        requireId(id, "id");
        Medico medico = medicoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No existe el médico con id " + id));
        return applyMedicoUpdate(medico, nombre, numeroRegistro, usuarioId);
    }

    @Transactional
    public Enfermero updateEnfermero(Long id, String nombre, Long usuarioId) {
        requireId(id, "id");
        Enfermero enfermero = enfermeroRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No existe el enfermero con id " + id));
        return applyEnfermeroUpdate(enfermero, nombre, usuarioId);
    }
    
    @Transactional
    public Profesional update(Long id, String nombre, String numeroRegistro, Long usuarioId) {
        Profesional existente = findById(id);
        if (existente instanceof Medico medico) {
            return applyMedicoUpdate(medico, nombre, numeroRegistro, usuarioId);
        }
        if (existente instanceof Enfermero enfermero) {
            if (numeroRegistro != null && !numeroRegistro.isBlank()) {
                throw new IllegalArgumentException("Un enfermero no puede tener número de registro");
            }
            return applyEnfermeroUpdate(enfermero, nombre, usuarioId);
        }
        throw new IllegalStateException("Tipo de profesional no soportado: " + existente.getClass().getSimpleName());
    }

    // ---------- delete ----------

    @Transactional
    public void delete(Long id) {
        Profesional existente = findById(id);
        profesionalRepository.delete(existente);
        profesionalRepository.flush();
    }

    // ---------- coches (servicio de parking) ----------

    /** Registra un coche del profesional en Garaje si no supera su cupo ({@link Profesional#getMaxCoches()}). */
    public MatriculaParkingResponse anadirCoche(Long profesionalId, String matricula) {
        String matriculaNormalizada = normalizarMatricula(matricula);
        Profesional profesional = findById(profesionalId);
        long actuales = parkingClient.contarMatriculasPorProfesional(profesionalId);
        if (!profesional.puedeMeterMasCoches(Math.toIntExact(actuales))) {
            throw new LimiteCochesExcedidoException("El profesional con id " + profesionalId
                    + " ya tiene el máximo de coches permitido (" + profesional.getMaxCoches() + ")");
        }
        return parkingClient.registrarMatricula(profesionalId, matriculaNormalizada);
    }

    /** Elimina de Garaje la matrícula indicada, solo si pertenece al profesional. */
    public void eliminarCoche(Long profesionalId, String matricula) {
        String matriculaNormalizada = normalizarMatricula(matricula);
        findById(profesionalId);
        List<MatriculaParkingResponse> coches = parkingClient.obtenerMatriculasPorProfesional(profesionalId);
        MatriculaParkingResponse encontrado = coches.stream()
                .filter(c -> c.matricula() != null
                        && c.matricula().trim().toUpperCase(Locale.ROOT).equals(matriculaNormalizada))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("El profesional con id " + profesionalId
                        + " no tiene registrada la matrícula " + matriculaNormalizada));
        parkingClient.eliminarMatricula(encontrado.id());
    }

    public List<MatriculaParkingResponse> obtenerCoches(Long profesionalId) {
        findById(profesionalId);
        return parkingClient.obtenerMatriculasPorProfesional(profesionalId);
    }

    public List<EstanciaParkingResponse> obtenerHistorial(Long profesionalId) {
        findById(profesionalId);
        return parkingClient.obtenerHistorialPorProfesional(profesionalId);
    }

    public List<EstanciaParkingResponse> obtenerCochesDentro(Long profesionalId) {
        findById(profesionalId);
        return parkingClient.obtenerCochesDentroPorProfesional(profesionalId);
    }

    // ---------- helpers ----------

    private static String normalizarMatricula(String matricula) {
        if (matricula == null || matricula.isBlank()) {
            throw new IllegalArgumentException("La matrícula es obligatoria");
        }
        return matricula.trim().toUpperCase(Locale.ROOT);
    }

    private Medico applyMedicoUpdate(Medico medico, String nombre, String numeroRegistro, Long usuarioId) {
        String nombreTrimmed = requireText(nombre, "nombre del profesional");
        String numeroTrimmed = requireText(numeroRegistro, "número de registro");
        medicoRepository.findByNumeroRegistro(numeroTrimmed).ifPresent(otro -> {
            if (!otro.getId().equals(medico.getId())) {
                throw new DuplicateResourceException("Ya existe un médico con número de registro " + numeroTrimmed);
            }
        });
        Usuario usuario = resolveUsuarioParaUpdate(medico, usuarioId, Rol.MEDICO);
        medico.setNombre(nombreTrimmed);
        medico.setNumeroRegistro(numeroTrimmed);
        medico.setUsuario(usuario);
        return medicoRepository.saveAndFlush(medico);
    }

    private Enfermero applyEnfermeroUpdate(Enfermero enfermero, String nombre, Long usuarioId) {
        String nombreTrimmed = requireText(nombre, "nombre del profesional");
        Usuario usuario = resolveUsuarioParaUpdate(enfermero, usuarioId, Rol.ENFERMERO);
        enfermero.setNombre(nombreTrimmed);
        enfermero.setUsuario(usuario);
        return enfermeroRepository.saveAndFlush(enfermero);
    }

    /** {@code null} desvincula; en otro caso exige rol compatible y que no esté vinculado a otro profesional. */
    private Usuario resolveUsuarioParaUpdate(Profesional profesional, Long usuarioId, Rol rolRequerido) {
        if (usuarioId == null) {
            return null;
        }
        Usuario usuario = loadUsuarioConRol(usuarioId, rolRequerido);
        profesionalRepository.findByUsuarioId(usuarioId).ifPresent(otro -> {
            if (!otro.getId().equals(profesional.getId())) {
                throw usuarioYaVinculado(usuarioId);
            }
        });
        return usuario;
    }

    private Usuario loadUsuarioConRol(Long usuarioId, Rol rolRequerido) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("No existe el usuario con id " + usuarioId));
        if (usuario.getRol() != rolRequerido) {
            throw new IllegalArgumentException(
                    "El usuario con id " + usuarioId + " debe tener rol " + rolRequerido + " (tiene " + usuario.getRol() + ")");
        }
        return usuario;
    }

    private static DuplicateResourceException usuarioYaVinculado(Long usuarioId) {
        return new DuplicateResourceException("El usuario con id " + usuarioId + " ya está vinculado a otro profesional");
    }

    private static String requireText(String value, String campo) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("El " + campo + " es obligatorio");
        }
        return value.trim();
    }

    private static void requireId(Long id, String campo) {
        if (id == null) {
            throw new IllegalArgumentException("El " + campo + " es obligatorio");
        }
    }
}
