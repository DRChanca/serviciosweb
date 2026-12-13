package com.example.garaje.service;

import com.example.garaje.exception.DuplicateResourceException;
import com.example.garaje.exception.ResourceNotFoundException;
import com.example.garaje.model.MatriculaRegistrada;
import com.example.garaje.repository.MatriculaRegistradaRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import(MatriculaRegistradaService.class)
class MatriculaRegistradaServiceTest {

    @Autowired private MatriculaRegistradaService service;
    @Autowired private MatriculaRegistradaRepository repository;
    @Autowired private EntityManager em;

    private void clear() {
        em.flush();
        em.clear();
    }

    // ---------- create ----------

    @Test
    void createNormalizaYPersiste() {
        MatriculaRegistrada m = service.create("  1234 abc ", 7L);
        clear();

        MatriculaRegistrada leida = repository.findById(m.getId()).orElseThrow();
        assertThat(leida.getMatricula()).isEqualTo("1234 ABC");
        assertThat(leida.getProfesionalId()).isEqualTo(7L);
    }

    @Test
    void createDuplicadaIgnorandoMayusculasYEspaciosSeRechaza() {
        service.create("1234 ABC", 1L);

        assertThatThrownBy(() -> service.create("  1234 abc  ", 2L))
                .isInstanceOf(DuplicateResourceException.class);
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void createRechazaNulosYBlancos() {
        assertThatThrownBy(() -> service.create(null, 1L)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create("   ", 1L)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create("1234 ABC", null)).isInstanceOf(IllegalArgumentException.class);
        assertThat(repository.count()).isZero();
    }

    // ---------- lecturas ----------

    @Test
    void findByIdDevuelveLaMatriculaOLanza404() {
        MatriculaRegistrada m = service.create("1234 ABC", 1L);
        clear();

        assertThat(service.findById(m.getId()).getMatricula()).isEqualTo("1234 ABC");
        assertThatThrownBy(() -> service.findById(9999L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findAllDevuelveTodas() {
        assertThat(service.findAll()).isEmpty();
        service.create("1111 AAA", 1L);
        service.create("2222 BBB", 2L);
        clear();

        assertThat(service.findAll())
                .extracting(MatriculaRegistrada::getMatricula)
                .containsExactlyInAnyOrder("1111 AAA", "2222 BBB");
    }

    @Test
    void findYCountPorProfesional() {
        service.create("1111 AAA", 5L);
        service.create("2222 BBB", 5L);
        service.create("3333 CCC", 6L);
        clear();

        assertThat(service.findByProfesionalId(5L))
                .extracting(MatriculaRegistrada::getMatricula)
                .containsExactlyInAnyOrder("1111 AAA", "2222 BBB");
        assertThat(service.findByProfesionalId(99L)).isEmpty();
        assertThat(service.countByProfesionalId(5L)).isEqualTo(2);
        assertThat(service.countByProfesionalId(6L)).isEqualTo(1);
        assertThat(service.countByProfesionalId(99L)).isZero();
        assertThatThrownBy(() -> service.findByProfesionalId(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.countByProfesionalId(null)).isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- update ----------

    @Test
    void updateMismaMatriculaCambiandoProfesional() {
        MatriculaRegistrada m = service.create("1234 ABC", 1L);

        service.update(m.getId(), " 1234 abc ", 2L);
        clear();

        MatriculaRegistrada leida = repository.findById(m.getId()).orElseThrow();
        assertThat(leida.getMatricula()).isEqualTo("1234 ABC");
        assertThat(leida.getProfesionalId()).isEqualTo(2L);
    }

    @Test
    void updateCambiandoMatricula() {
        MatriculaRegistrada m = service.create("1234 ABC", 1L);

        service.update(m.getId(), "5678 xyz", 1L);
        clear();

        assertThat(repository.findById(m.getId()).orElseThrow().getMatricula()).isEqualTo("5678 XYZ");
        assertThat(repository.existsByMatriculaIgnoreCase("1234 ABC")).isFalse();
    }

    @Test
    void updateAMatriculaDeOtraSeRechaza() {
        service.create("1111 AAA", 1L);
        MatriculaRegistrada otra = service.create("2222 BBB", 2L);
        clear();

        assertThatThrownBy(() -> service.update(otra.getId(), " 1111 aaa", 2L))
                .isInstanceOf(DuplicateResourceException.class);
        clear();
        assertThat(repository.findById(otra.getId()).orElseThrow().getMatricula()).isEqualTo("2222 BBB");
    }

    @Test
    void updateValidaEntradaYExistencia() {
        MatriculaRegistrada m = service.create("1234 ABC", 1L);

        assertThatThrownBy(() -> service.update(9999L, "1234 ABC", 1L))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.update(m.getId(), null, 1L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(m.getId(), "  ", 1L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(m.getId(), "1234 ABC", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- delete ----------

    @Test
    void deleteEliminaOLanza404() {
        MatriculaRegistrada m = service.create("1234 ABC", 1L);

        service.delete(m.getId());
        clear();

        assertThat(repository.existsById(m.getId())).isFalse();
        assertThatThrownBy(() -> service.delete(m.getId())).isInstanceOf(ResourceNotFoundException.class);
    }
}
