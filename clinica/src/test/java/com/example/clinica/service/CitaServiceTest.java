package com.example.clinica.service;

import com.example.clinica.exception.ResourceNotFoundException;
import com.example.clinica.model.Cita;
import com.example.clinica.model.Enfermero;
import com.example.clinica.model.Medico;
import com.example.clinica.model.Paciente;
import com.example.clinica.repository.CitaRepository;
import com.example.clinica.repository.PacienteRepository;
import com.example.clinica.repository.ProfesionalRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import(CitaService.class)
class CitaServiceTest {

    private static final LocalDateTime F1 = LocalDateTime.of(2027, 1, 10, 9, 0);
    private static final LocalDateTime F2 = LocalDateTime.of(2027, 1, 10, 10, 30);
    private static final LocalDateTime F3 = LocalDateTime.of(2027, 1, 11, 12, 0);

    @Autowired private CitaService service;
    @Autowired private CitaRepository citaRepository;
    @Autowired private ProfesionalRepository profesionalRepository;
    @Autowired private PacienteRepository pacienteRepository;
    @Autowired private EntityManager em;

    private Medico medico;
    private Enfermero enfermero;
    private Paciente paciente1;
    private Paciente paciente2;

    @BeforeEach
    void setUp() {
        medico = profesionalRepository.saveAndFlush(new Medico("Dra. López", null, "REG-001"));
        enfermero = profesionalRepository.saveAndFlush(new Enfermero("Juan Pérez", null));
        paciente1 = pacienteRepository.saveAndFlush(new Paciente("Ana García", null));
        paciente2 = pacienteRepository.saveAndFlush(new Paciente("Luis Martín", null));
        clear();
    }

    private void clear() {
        em.flush();
        em.clear();
    }

    // ---------- create ----------

    @Test
    void createConMedicoPersiste() {
        Cita c = service.create(medico.getId(), paciente1.getId(), F1);
        clear();

        Cita leida = citaRepository.findById(c.getId()).orElseThrow();
        assertThat(leida.getProfesional().getId()).isEqualTo(medico.getId());
        assertThat(leida.getPaciente().getId()).isEqualTo(paciente1.getId());
        assertThat(leida.getFecha()).isEqualTo(F1);
    }

    @Test
    void createConEnfermeroPersiste() {
        Cita c = service.create(enfermero.getId(), paciente2.getId(), F2);
        clear();

        Cita leida = citaRepository.findById(c.getId()).orElseThrow();
        assertThat(leida.getProfesional().getId()).isEqualTo(enfermero.getId());
        assertThat(leida.getPaciente().getId()).isEqualTo(paciente2.getId());
        assertThat(leida.getFecha()).isEqualTo(F2);
    }

    @Test
    void createRechazaNulos() {
        assertThatThrownBy(() -> service.create(null, paciente1.getId(), F1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create(medico.getId(), null, F1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create(medico.getId(), paciente1.getId(), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(citaRepository.count()).isZero();
    }

    @Test
    void createConProfesionalOPacienteInexistenteLanza404() {
        assertThatThrownBy(() -> service.create(9999L, paciente1.getId(), F1))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.create(medico.getId(), 9999L, F1))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(citaRepository.count()).isZero();
    }

    // ---------- lecturas ----------

    @Test
    void findByIdDevuelveLaCitaOLanzaError() {
        Cita c = service.create(medico.getId(), paciente1.getId(), F1);
        clear();

        Cita leida = service.findById(c.getId());
        assertThat(leida.getFecha()).isEqualTo(F1);
        assertThat(leida.getProfesional().getId()).isEqualTo(medico.getId());
        assertThatThrownBy(() -> service.findById(9999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.findById(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findAllDevuelveTodas() {
        assertThat(service.findAll()).isEmpty();
        Cita a = service.create(medico.getId(), paciente1.getId(), F1);
        Cita b = service.create(enfermero.getId(), paciente2.getId(), F2);
        clear();

        assertThat(service.findAll())
                .extracting(Cita::getId)
                .containsExactlyInAnyOrder(a.getId(), b.getId());
    }

    @Test
    void findByPacienteIdOrdenadoPorFechaAsc() {
        Cita c3 = service.create(medico.getId(), paciente1.getId(), F3);
        Cita c1 = service.create(enfermero.getId(), paciente1.getId(), F1);
        Cita c2 = service.create(medico.getId(), paciente1.getId(), F2);
        service.create(medico.getId(), paciente2.getId(), F1);
        clear();

        assertThat(service.findByPacienteId(paciente1.getId()))
                .extracting(Cita::getId)
                .containsExactly(c1.getId(), c2.getId(), c3.getId());
        assertThat(service.findByPacienteId(9999L)).isEmpty();
        assertThatThrownBy(() -> service.findByPacienteId(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findByProfesionalIdOrdenadoPorFechaAsc() {
        Cita c2 = service.create(medico.getId(), paciente2.getId(), F2);
        Cita c3 = service.create(medico.getId(), paciente1.getId(), F3);
        Cita c1 = service.create(medico.getId(), paciente1.getId(), F1);
        service.create(enfermero.getId(), paciente1.getId(), F1);
        clear();

        assertThat(service.findByProfesionalId(medico.getId()))
                .extracting(Cita::getId)
                .containsExactly(c1.getId(), c2.getId(), c3.getId());
        assertThat(service.findByProfesionalId(9999L)).isEmpty();
        assertThatThrownBy(() -> service.findByProfesionalId(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findByProfesionalIdAndFechaBetweenIncluyeExtremosYOrdena() {
        Cita c3 = service.create(medico.getId(), paciente1.getId(), F3);
        Cita c2 = service.create(medico.getId(), paciente2.getId(), F2);
        Cita c1 = service.create(medico.getId(), paciente1.getId(), F1);
        service.create(enfermero.getId(), paciente1.getId(), F2);
        clear();

        assertThat(service.findByProfesionalIdAndFechaBetween(medico.getId(), F1, F2))
                .extracting(Cita::getId)
                .containsExactly(c1.getId(), c2.getId());
        assertThat(service.findByProfesionalIdAndFechaBetween(medico.getId(), F1, F3))
                .extracting(Cita::getId)
                .containsExactly(c1.getId(), c2.getId(), c3.getId());
        assertThat(service.findByProfesionalIdAndFechaBetween(medico.getId(), F2, F2))
                .extracting(Cita::getId)
                .containsExactly(c2.getId());
        assertThat(service.findByProfesionalIdAndFechaBetween(medico.getId(),
                F3.plusMinutes(1), F3.plusDays(1))).isEmpty();
    }

    @Test
    void findByProfesionalIdAndFechaBetweenValidaArgumentos() {
        Long id = medico.getId();
        assertThatThrownBy(() -> service.findByProfesionalIdAndFechaBetween(null, F1, F2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findByProfesionalIdAndFechaBetween(id, null, F2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findByProfesionalIdAndFechaBetween(id, F1, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findByProfesionalIdAndFechaBetween(id, F2, F1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- update ----------

    @Test
    void updateCambiaProfesionalPacienteYFecha() {
        Cita c = service.create(medico.getId(), paciente1.getId(), F1);
        clear();

        service.update(c.getId(), enfermero.getId(), paciente2.getId(), F3);
        clear();

        Cita leida = citaRepository.findById(c.getId()).orElseThrow();
        assertThat(leida.getProfesional().getId()).isEqualTo(enfermero.getId());
        assertThat(leida.getPaciente().getId()).isEqualTo(paciente2.getId());
        assertThat(leida.getFecha()).isEqualTo(F3);
        assertThat(citaRepository.count()).isEqualTo(1);
    }

    @Test
    void updateValidaEntradaYExistencia() {
        Cita c = service.create(medico.getId(), paciente1.getId(), F1);
        clear();
        Long id = c.getId();

        assertThatThrownBy(() -> service.update(9999L, medico.getId(), paciente1.getId(), F2))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.update(null, medico.getId(), paciente1.getId(), F2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(id, null, paciente1.getId(), F2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(id, medico.getId(), null, F2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(id, medico.getId(), paciente1.getId(), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(id, 9999L, paciente1.getId(), F2))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.update(id, medico.getId(), 9999L, F2))
                .isInstanceOf(ResourceNotFoundException.class);
        clear();

        Cita leida = citaRepository.findById(id).orElseThrow();
        assertThat(leida.getProfesional().getId()).isEqualTo(medico.getId());
        assertThat(leida.getPaciente().getId()).isEqualTo(paciente1.getId());
        assertThat(leida.getFecha()).isEqualTo(F1);
    }

    // ---------- delete ----------

    @Test
    void deleteEliminaCitaManteniendoPacienteYProfesional() {
        Cita c = service.create(medico.getId(), paciente1.getId(), F1);
        clear();

        service.delete(c.getId());
        clear();

        assertThat(citaRepository.existsById(c.getId())).isFalse();
        assertThat(profesionalRepository.existsById(medico.getId())).isTrue();
        assertThat(pacienteRepository.existsById(paciente1.getId())).isTrue();
    }

    @Test
    void deleteInexistenteLanza404() {
        assertThatThrownBy(() -> service.delete(9999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
