package com.example.clinica.service;

import com.example.clinica.exception.ResourceNotFoundException;
import com.example.clinica.model.Enfermero;
import com.example.clinica.model.EstadoTratamiento;
import com.example.clinica.model.Medico;
import com.example.clinica.model.Paciente;
import com.example.clinica.model.Tratamiento;
import com.example.clinica.repository.PacienteRepository;
import com.example.clinica.repository.ProfesionalRepository;
import com.example.clinica.repository.TratamientoRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import(TratamientoService.class)
class TratamientoServiceTest {

    private static final long NO_EXISTE = 999_999L;

    @Autowired private TratamientoService service;
    @Autowired private TratamientoRepository repository;
    @Autowired private ProfesionalRepository profesionalRepository;
    @Autowired private PacienteRepository pacienteRepository;
    @Autowired private EntityManager em;

    private Medico medico;
    private Enfermero enfermero;
    private Paciente paciente1;
    private Paciente paciente2;

    @BeforeEach
    void setUp() {
        medico = new Medico("Dra. Ruiz", null, "REG-001");
        enfermero = new Enfermero("Enf. López", null);
        paciente1 = new Paciente("Ana", null);
        paciente2 = new Paciente("Luis", null);
        em.persist(medico);
        em.persist(enfermero);
        em.persist(paciente1);
        em.persist(paciente2);
        clear();
    }

    private void clear() {
        em.flush();
        em.clear();
    }

    // ---------- create ----------

    @Test
    void createConEstadoNuloQuedaEnCursoConMedico() {
        Tratamiento t = service.create("  Fisioterapia  ", medico.getId(), paciente1.getId(), null);
        clear();

        Tratamiento leido = repository.findById(t.getId()).orElseThrow();
        assertThat(leido.getNombre()).isEqualTo("Fisioterapia");
        assertThat(leido.getEstado()).isEqualTo(EstadoTratamiento.EN_CURSO);
        assertThat(leido.getProfesional().getId()).isEqualTo(medico.getId());
        assertThat(leido.getPaciente().getId()).isEqualTo(paciente1.getId());
    }

    @Test
    void createConEstadoExplicitoYEnfermero() {
        Tratamiento parado = service.create("Curas", enfermero.getId(), paciente1.getId(), EstadoTratamiento.PARADO);
        Tratamiento fin = service.create("Vendaje", enfermero.getId(), paciente2.getId(), EstadoTratamiento.FINALIZADO);
        clear();

        Tratamiento leidoParado = repository.findById(parado.getId()).orElseThrow();
        assertThat(leidoParado.getEstado()).isEqualTo(EstadoTratamiento.PARADO);
        assertThat(leidoParado.getProfesional().getId()).isEqualTo(enfermero.getId());
        Tratamiento leidoFin = repository.findById(fin.getId()).orElseThrow();
        assertThat(leidoFin.getEstado()).isEqualTo(EstadoTratamiento.FINALIZADO);
        assertThat(leidoFin.getPaciente().getId()).isEqualTo(paciente2.getId());
    }

    @Test
    void createRechazaNulosYBlancos() {
        Long m = medico.getId();
        Long p = paciente1.getId();
        assertThatThrownBy(() -> service.create(null, m, p, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create("   ", m, p, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create("", m, p, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create("X", null, p, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create("X", m, null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThat(repository.count()).isZero();
    }

    @Test
    void createConProfesionalOPacienteInexistenteLanza404() {
        assertThatThrownBy(() -> service.create("X", NO_EXISTE, paciente1.getId(), null))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.create("X", medico.getId(), NO_EXISTE, null))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(repository.count()).isZero();
    }

    // ---------- lecturas ----------

    @Test
    void findByIdDevuelveElTratamientoOLanza() {
        Tratamiento t = service.create("Fisioterapia", medico.getId(), paciente1.getId(), null);
        clear();

        assertThat(service.findById(t.getId()).getNombre()).isEqualTo("Fisioterapia");
        assertThatThrownBy(() -> service.findById(NO_EXISTE)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.findById(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findAllDevuelveTodos() {
        assertThat(service.findAll()).isEmpty();
        service.create("A", medico.getId(), paciente1.getId(), null);
        service.create("B", enfermero.getId(), paciente2.getId(), EstadoTratamiento.PARADO);
        clear();

        assertThat(service.findAll())
                .extracting(Tratamiento::getNombre)
                .containsExactlyInAnyOrder("A", "B");
    }

    @Test
    void findByPacienteIdFiltra() {
        service.create("A", medico.getId(), paciente1.getId(), null);
        service.create("B", enfermero.getId(), paciente1.getId(), null);
        service.create("C", medico.getId(), paciente2.getId(), null);
        clear();

        assertThat(service.findByPacienteId(paciente1.getId()))
                .extracting(Tratamiento::getNombre)
                .containsExactlyInAnyOrder("A", "B");
        assertThat(service.findByPacienteId(paciente2.getId()))
                .extracting(Tratamiento::getNombre)
                .containsExactly("C");
        assertThat(service.findByPacienteId(NO_EXISTE)).isEmpty();
        assertThatThrownBy(() -> service.findByPacienteId(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findByProfesionalIdFiltra() {
        service.create("A", medico.getId(), paciente1.getId(), null);
        service.create("B", enfermero.getId(), paciente1.getId(), null);
        service.create("C", medico.getId(), paciente2.getId(), null);
        clear();

        assertThat(service.findByProfesionalId(medico.getId()))
                .extracting(Tratamiento::getNombre)
                .containsExactlyInAnyOrder("A", "C");
        assertThat(service.findByProfesionalId(enfermero.getId()))
                .extracting(Tratamiento::getNombre)
                .containsExactly("B");
        assertThat(service.findByProfesionalId(NO_EXISTE)).isEmpty();
        assertThatThrownBy(() -> service.findByProfesionalId(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findByEstadoFiltra() {
        service.create("A", medico.getId(), paciente1.getId(), null);
        service.create("B", enfermero.getId(), paciente1.getId(), EstadoTratamiento.PARADO);
        service.create("C", medico.getId(), paciente2.getId(), EstadoTratamiento.EN_CURSO);
        clear();

        assertThat(service.findByEstado(EstadoTratamiento.EN_CURSO))
                .extracting(Tratamiento::getNombre)
                .containsExactlyInAnyOrder("A", "C");
        assertThat(service.findByEstado(EstadoTratamiento.PARADO))
                .extracting(Tratamiento::getNombre)
                .containsExactly("B");
        assertThat(service.findByEstado(EstadoTratamiento.FINALIZADO)).isEmpty();
        assertThatThrownBy(() -> service.findByEstado(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findByPacienteIdAndEstadoFiltra() {
        service.create("A", medico.getId(), paciente1.getId(), null);
        service.create("B", enfermero.getId(), paciente1.getId(), EstadoTratamiento.FINALIZADO);
        service.create("C", medico.getId(), paciente2.getId(), EstadoTratamiento.FINALIZADO);
        clear();

        assertThat(service.findByPacienteIdAndEstado(paciente1.getId(), EstadoTratamiento.FINALIZADO))
                .extracting(Tratamiento::getNombre)
                .containsExactly("B");
        assertThat(service.findByPacienteIdAndEstado(paciente1.getId(), EstadoTratamiento.EN_CURSO))
                .extracting(Tratamiento::getNombre)
                .containsExactly("A");
        assertThat(service.findByPacienteIdAndEstado(paciente2.getId(), EstadoTratamiento.PARADO)).isEmpty();
        assertThatThrownBy(() -> service.findByPacienteIdAndEstado(null, EstadoTratamiento.EN_CURSO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findByPacienteIdAndEstado(paciente1.getId(), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- update ----------

    @Test
    void updateCambiaTodosLosCampos() {
        Tratamiento t = service.create("Fisioterapia", medico.getId(), paciente1.getId(), null);
        clear();

        service.update(t.getId(), "  Rehabilitación  ", enfermero.getId(), paciente2.getId(),
                EstadoTratamiento.FINALIZADO);
        clear();

        Tratamiento leido = repository.findById(t.getId()).orElseThrow();
        assertThat(leido.getNombre()).isEqualTo("Rehabilitación");
        assertThat(leido.getProfesional().getId()).isEqualTo(enfermero.getId());
        assertThat(leido.getPaciente().getId()).isEqualTo(paciente2.getId());
        assertThat(leido.getEstado()).isEqualTo(EstadoTratamiento.FINALIZADO);
    }

    @Test
    void updateValidaEntrada() {
        Tratamiento t = service.create("Fisioterapia", medico.getId(), paciente1.getId(), null);
        Long id = t.getId();
        Long m = medico.getId();
        Long p = paciente1.getId();
        EstadoTratamiento e = EstadoTratamiento.PARADO;
        clear();

        assertThatThrownBy(() -> service.update(id, null, m, p, e)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(id, "  ", m, p, e)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(id, "X", null, p, e)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(id, "X", m, null, e)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(id, "X", m, p, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(null, "X", m, p, e)).isInstanceOf(IllegalArgumentException.class);
        clear();

        Tratamiento leido = repository.findById(id).orElseThrow();
        assertThat(leido.getNombre()).isEqualTo("Fisioterapia");
        assertThat(leido.getEstado()).isEqualTo(EstadoTratamiento.EN_CURSO);
    }

    @Test
    void updateConRecursosInexistentesLanza404() {
        Tratamiento t = service.create("Fisioterapia", medico.getId(), paciente1.getId(), null);
        Long id = t.getId();
        clear();

        assertThatThrownBy(() -> service.update(NO_EXISTE, "X", medico.getId(), paciente1.getId(),
                EstadoTratamiento.PARADO)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.update(id, "X", NO_EXISTE, paciente1.getId(),
                EstadoTratamiento.PARADO)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.update(id, "X", medico.getId(), NO_EXISTE,
                EstadoTratamiento.PARADO)).isInstanceOf(ResourceNotFoundException.class);
        clear();

        Tratamiento leido = repository.findById(id).orElseThrow();
        assertThat(leido.getNombre()).isEqualTo("Fisioterapia");
        assertThat(leido.getProfesional().getId()).isEqualTo(medico.getId());
        assertThat(leido.getPaciente().getId()).isEqualTo(paciente1.getId());
    }

    // ---------- delete ----------

    @Test
    void deleteEliminaManteniendoPacienteYProfesional() {
        Tratamiento t = service.create("Fisioterapia", medico.getId(), paciente1.getId(), null);
        clear();

        service.delete(t.getId());
        clear();

        assertThat(repository.existsById(t.getId())).isFalse();
        assertThat(pacienteRepository.existsById(paciente1.getId())).isTrue();
        assertThat(profesionalRepository.existsById(medico.getId())).isTrue();
        assertThatThrownBy(() -> service.delete(t.getId())).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteInexistenteONuloFalla() {
        assertThatThrownBy(() -> service.delete(NO_EXISTE)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
