package com.example.clinica.service;

import com.example.clinica.exception.ResourceNotFoundException;
import com.example.clinica.model.Enfermero;
import com.example.clinica.model.Medico;
import com.example.clinica.model.Nomina;
import com.example.clinica.repository.NominaRepository;
import com.example.clinica.repository.ProfesionalRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import(NominaService.class)
class NominaServiceTest {

    @Autowired private NominaService service;
    @Autowired private NominaRepository nominaRepository;
    @Autowired private ProfesionalRepository profesionalRepository;
    @Autowired private EntityManager em;

    private Long medicoId;
    private Long enfermeroId;

    @BeforeEach
    void setUp() {
        medicoId = profesionalRepository.saveAndFlush(new Medico("Ana Médica", null, "REG-001")).getId();
        enfermeroId = profesionalRepository.saveAndFlush(new Enfermero("Luis Enfermero", null)).getId();
        clear();
    }

    private void clear() {
        em.flush();
        em.clear();
    }

    // ---------- create ----------

    @Test
    void createParaMedicoPersiste() {
        Nomina n = service.create(new BigDecimal("3000.00"), medicoId);
        clear();

        Nomina leida = nominaRepository.findById(n.getId()).orElseThrow();
        assertThat(leida.getDineroAlMes()).isEqualByComparingTo("3000.00");
        assertThat(leida.getProfesional().getId()).isEqualTo(medicoId);
    }

    @Test
    void createParaEnfermeroConDecimalesPersiste() {
        Nomina n = service.create(new BigDecimal("2500.50"), enfermeroId);
        clear();

        Nomina leida = nominaRepository.findById(n.getId()).orElseThrow();
        assertThat(leida.getDineroAlMes()).isEqualByComparingTo("2500.50");
        assertThat(leida.getProfesional().getId()).isEqualTo(enfermeroId);
    }

    @Test
    void createConCeroEsValido() {
        Nomina n = service.create(BigDecimal.ZERO, medicoId);
        clear();

        assertThat(nominaRepository.findById(n.getId()).orElseThrow().getDineroAlMes())
                .isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void createRechazaDineroNuloONegativo() {
        assertThatThrownBy(() -> service.create(null, medicoId)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create(new BigDecimal("-0.01"), medicoId))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(nominaRepository.count()).isZero();
    }

    @Test
    void createRechazaProfesionalNuloOInexistente() {
        assertThatThrownBy(() -> service.create(BigDecimal.TEN, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create(BigDecimal.TEN, 9999L))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(nominaRepository.count()).isZero();
    }

    // ---------- lecturas ----------

    @Test
    void findByIdDevuelveLaNominaOLanzaError() {
        Nomina n = service.create(new BigDecimal("1800.00"), enfermeroId);
        clear();

        assertThat(service.findById(n.getId()).getDineroAlMes()).isEqualByComparingTo("1800.00");
        assertThatThrownBy(() -> service.findById(9999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.findById(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findAllDevuelveTodas() {
        assertThat(service.findAll()).isEmpty();
        Nomina a = service.create(new BigDecimal("3000.00"), medicoId);
        Nomina b = service.create(new BigDecimal("2000.00"), enfermeroId);
        clear();

        assertThat(service.findAll())
                .extracting(Nomina::getId)
                .containsExactlyInAnyOrder(a.getId(), b.getId());
    }

    @Test
    void findByProfesionalIdDevuelveSusNominas() {
        Nomina a = service.create(new BigDecimal("3000.00"), medicoId);
        Nomina b = service.create(new BigDecimal("3100.00"), medicoId);
        Nomina c = service.create(new BigDecimal("2000.00"), enfermeroId);
        clear();

        assertThat(service.findByProfesionalId(medicoId))
                .extracting(Nomina::getId)
                .containsExactlyInAnyOrder(a.getId(), b.getId());
        assertThat(service.findByProfesionalId(enfermeroId))
                .extracting(Nomina::getId)
                .containsExactly(c.getId());
        assertThat(service.findByProfesionalId(9999L)).isEmpty();
        assertThatThrownBy(() -> service.findByProfesionalId(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findByProfesionalIdSinNominasDevuelveListaVacia() {
        service.create(new BigDecimal("3000.00"), medicoId);
        clear();

        assertThat(service.findByProfesionalId(enfermeroId)).isEmpty();
    }

    // ---------- update ----------

    @Test
    void updateCambiaImporte() {
        Nomina n = service.create(new BigDecimal("3000.00"), medicoId);
        clear();

        service.update(n.getId(), new BigDecimal("3250.75"), medicoId);
        clear();

        Nomina leida = nominaRepository.findById(n.getId()).orElseThrow();
        assertThat(leida.getDineroAlMes()).isEqualByComparingTo("3250.75");
        assertThat(leida.getProfesional().getId()).isEqualTo(medicoId);
    }

    @Test
    void updateReasignaProfesionalEntreMedicoYEnfermero() {
        Nomina n = service.create(new BigDecimal("3000.00"), medicoId);
        clear();

        service.update(n.getId(), new BigDecimal("2000.00"), enfermeroId);
        clear();
        assertThat(nominaRepository.findById(n.getId()).orElseThrow().getProfesional().getId())
                .isEqualTo(enfermeroId);
        assertThat(service.findByProfesionalId(medicoId)).isEmpty();

        service.update(n.getId(), BigDecimal.ZERO, medicoId);
        clear();
        Nomina leida = nominaRepository.findById(n.getId()).orElseThrow();
        assertThat(leida.getProfesional().getId()).isEqualTo(medicoId);
        assertThat(leida.getDineroAlMes()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void updateValidaEntradaYExistencia() {
        Nomina n = service.create(new BigDecimal("3000.00"), medicoId);
        clear();

        assertThatThrownBy(() -> service.update(9999L, BigDecimal.TEN, medicoId))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.update(null, BigDecimal.TEN, medicoId))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(n.getId(), null, medicoId))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(n.getId(), new BigDecimal("-1"), medicoId))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(n.getId(), BigDecimal.TEN, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(n.getId(), BigDecimal.TEN, 9999L))
                .isInstanceOf(ResourceNotFoundException.class);
        clear();

        Nomina leida = nominaRepository.findById(n.getId()).orElseThrow();
        assertThat(leida.getDineroAlMes()).isEqualByComparingTo("3000.00");
        assertThat(leida.getProfesional().getId()).isEqualTo(medicoId);
    }

    // ---------- delete ----------

    @Test
    void deleteEliminaNominaPeroNoProfesional() {
        Nomina n = service.create(new BigDecimal("3000.00"), medicoId);
        clear();

        service.delete(n.getId());
        clear();

        assertThat(nominaRepository.existsById(n.getId())).isFalse();
        assertThat(profesionalRepository.existsById(medicoId)).isTrue();
    }

    @Test
    void deleteInexistenteLanza404() {
        assertThatThrownBy(() -> service.delete(9999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
