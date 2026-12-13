package com.example.garaje.service;

import com.example.garaje.exception.DuplicateResourceException;
import com.example.garaje.exception.MatriculaNoAutorizadaException;
import com.example.garaje.exception.ResourceNotFoundException;
import com.example.garaje.model.Estancia;
import com.example.garaje.model.MatriculaRegistrada;
import com.example.garaje.repository.EstanciaRepository;
import com.example.garaje.repository.MatriculaRegistradaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import static com.example.garaje.service.MatriculaRegistradaService.requireMatricula;
import static com.example.garaje.service.MatriculaRegistradaService.requireProfesionalId;

@Service
@Transactional(readOnly = true)
public class EstanciaService {

    static final String SALIDA_ANTERIOR = "La hora de salida no puede ser anterior a la hora de llegada";

    private final EstanciaRepository estanciaRepository;
    private final MatriculaRegistradaRepository matriculaRegistradaRepository;
    private final Clock clock;

    @Autowired
    public EstanciaService(EstanciaRepository estanciaRepository,
                           MatriculaRegistradaRepository matriculaRegistradaRepository) {
        this(estanciaRepository, matriculaRegistradaRepository, Clock.systemDefaultZone());
    }

    EstanciaService(EstanciaRepository estanciaRepository,
                    MatriculaRegistradaRepository matriculaRegistradaRepository,
                    Clock clock) {
        this.estanciaRepository = estanciaRepository;
        this.matriculaRegistradaRepository = matriculaRegistradaRepository;
        this.clock = clock;
    }

    // ---------- CRUD ----------

    /** Registra la entrada de un coche ahora mismo. */
    @Transactional
    public Estancia create(String matricula) {
        return create(matricula, null, null);
    }

    @Transactional
    public Estancia create(String matricula, LocalDateTime horaLlegada, LocalDateTime horaSalida) {
        String norm = requireMatricula(matricula);
        LocalDateTime llegada = horaLlegada != null ? horaLlegada : LocalDateTime.now(clock);
        if (horaSalida != null && horaSalida.isBefore(llegada)) {
            throw new IllegalArgumentException(SALIDA_ANTERIOR);
        }
        if (horaSalida == null) {
            if (!matriculaRegistradaRepository.existsByMatriculaIgnoreCase(norm)) {
                throw new MatriculaNoAutorizadaException("La matrícula " + norm + " no está autorizada");
            }
            if (estanciaRepository.existsByMatriculaIgnoreCaseAndHoraSalidaIsNull(norm)) {
                throw new DuplicateResourceException("El coche " + norm + " ya está dentro del garaje");
            }
        }
        return estanciaRepository.saveAndFlush(new Estancia(norm, llegada, horaSalida));
    }

    public Estancia findById(Long id) {
        return estanciaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No existe la estancia con id " + id));
    }

    public List<Estancia> findAll() {
        return estanciaRepository.findAll();
    }

    @Transactional
    public Estancia update(Long id, String matricula, LocalDateTime horaLlegada, LocalDateTime horaSalida) {
        Estancia existente = findById(id);
        String norm = requireMatricula(matricula);
        if (horaLlegada == null) {
            throw new IllegalArgumentException("La hora de llegada es obligatoria");
        }
        if (horaSalida != null && horaSalida.isBefore(horaLlegada)) {
            throw new IllegalArgumentException(SALIDA_ANTERIOR);
        }
        if (horaSalida == null) {
            estanciaRepository.findByMatriculaIgnoreCaseAndHoraSalidaIsNull(norm)
                    .filter(abierta -> !abierta.getId().equals(existente.getId()))
                    .ifPresent(abierta -> {
                        throw new DuplicateResourceException("El coche " + norm + " ya está dentro del garaje");
                    });
        }
        existente.setMatricula(norm);
        existente.setHoraLlegada(horaLlegada);
        existente.setHoraSalida(horaSalida);
        return estanciaRepository.saveAndFlush(existente);
    }

    @Transactional
    public void delete(Long id) {
        Estancia existente = findById(id);
        estanciaRepository.delete(existente);
        estanciaRepository.flush();
    }

    // ---------- Dominio ----------

    public List<Estancia> obtenerCochesDentro() {
        return estanciaRepository.findByHoraSalidaIsNullOrderByHoraLlegadaAsc();
    }

    public List<Estancia> obtenerCochesDentro(Long profesionalId) {
        List<String> matriculas = matriculasDe(profesionalId);
        if (matriculas.isEmpty()) {
            return List.of();
        }
        return estanciaRepository.findByMatriculaInAndHoraSalidaIsNullOrderByHoraLlegadaAsc(matriculas);
    }

    /**
     * Registra la salida del coche. No exige que la matrícula siga registrada: un coche que
     * entró puede salir aunque después se haya modificado o borrado su matrícula.
     */
    @Transactional
    public Estancia sale(String matricula) {
        String norm = requireMatricula(matricula);
        Estancia abierta = estanciaRepository.findByMatriculaIgnoreCaseAndHoraSalidaIsNull(norm)
                .orElseThrow(() -> new ResourceNotFoundException("El coche " + norm + " no está dentro del garaje"));
        LocalDateTime ahora = LocalDateTime.now(clock);
        if (ahora.isBefore(abierta.getHoraLlegada())) {
            throw new IllegalArgumentException(SALIDA_ANTERIOR);
        }
        abierta.setHoraSalida(ahora);
        return estanciaRepository.saveAndFlush(abierta);
    }

    public List<Estancia> historialCochesPorProfesional(Long profesionalId) {
        List<String> matriculas = matriculasDe(profesionalId);
        if (matriculas.isEmpty()) {
            return List.of();
        }
        return estanciaRepository.findByMatriculaInOrderByHoraLlegadaDesc(matriculas);
    }

    private List<String> matriculasDe(Long profesionalId) {
        requireProfesionalId(profesionalId);
        return matriculaRegistradaRepository.findByProfesionalId(profesionalId).stream()
                .map(MatriculaRegistrada::getMatricula)
                .toList();
    }
}
