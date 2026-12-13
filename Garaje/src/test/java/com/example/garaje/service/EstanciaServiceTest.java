package com.example.garaje.service;

import com.example.garaje.exception.DuplicateResourceException;
import com.example.garaje.exception.MatriculaNoAutorizadaException;
import com.example.garaje.exception.ResourceNotFoundException;
import com.example.garaje.model.Estancia;
import com.example.garaje.model.MatriculaRegistrada;
import com.example.garaje.repository.EstanciaRepository;
import com.example.garaje.repository.MatriculaRegistradaRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class EstanciaServiceTest {

    private static final ZoneOffset ZONA = ZoneOffset.UTC;
    private static final LocalDateTime BASE = LocalDateTime.of(2026, 3, 10, 9, 0);

    @Autowired private EstanciaRepository estanciaRepository;
    @Autowired private MatriculaRegistradaRepository matriculaRepository;
    @Autowired private EntityManager em;

    private MutableClock clock;
    private EstanciaService service;

    /** Reloj manipulable para avanzar el tiempo de forma determinista. */
    private static final class MutableClock extends Clock {
        private Instant instant;

        MutableClock(LocalDateTime inicio) {
            this.instant = inicio.toInstant(ZONA);
        }

        void set(LocalDateTime t) {
            this.instant = t.toInstant(ZONA);
        }

        void advance(Duration d) {
            this.instant = instant.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZONA;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    @BeforeEach
    void setUp() {
        clock = new MutableClock(BASE);
        service = new EstanciaService(estanciaRepository, matriculaRepository, clock);
    }

    private void clear() {
        em.flush();
        em.clear();
    }

    private void registrar(String matricula, Long profesionalId) {
        matriculaRepository.saveAndFlush(new MatriculaRegistrada(matricula, profesionalId));
    }

    // ---------- create ----------

    @Test
    void createSinHoraUsaElRelojYNormaliza() {
        registrar("1234 ABC", 1L);

        Estancia e = service.create("  1234 abc ");
        clear();

        Estancia leida = estanciaRepository.findById(e.getId()).orElseThrow();
        assertThat(leida.getMatricula()).isEqualTo("1234 ABC");
        assertThat(leida.getHoraLlegada()).isEqualTo(BASE);
        assertThat(leida.getHoraSalida()).isNull();
    }

    @Test
    void createConLlegadaExplicita() {
        registrar("1234 ABC", 1L);

        Estancia e = service.create("1234 ABC", BASE.minusHours(2), null);
        clear();

        Estancia leida = estanciaRepository.findById(e.getId()).orElseThrow();
        assertThat(leida.getHoraLlegada()).isEqualTo(BASE.minusHours(2));
        assertThat(leida.getHoraSalida()).isNull();
    }

    @Test
    void createDeMatriculaNoAutorizadaSeRechaza() {
        assertThatThrownBy(() -> service.create("9999 ZZZ"))
                .isInstanceOf(MatriculaNoAutorizadaException.class);
        assertThat(estanciaRepository.count()).isZero();
    }

    @Test
    void createDeCocheYaDentroSeRechaza() {
        registrar("1234 ABC", 1L);
        service.create("1234 ABC");
        clock.advance(Duration.ofMinutes(5));

        assertThatThrownBy(() -> service.create(" 1234 abc "))
                .isInstanceOf(DuplicateResourceException.class);
        assertThat(estanciaRepository.count()).isEqualTo(1);
    }

    @Test
    void createHistoricoConSalidaNoExigeMatriculaRegistradaNiUnicidad() {
        registrar("1234 ABC", 1L);
        service.create("1234 ABC");

        Estancia historica = service.create("1234 abc", BASE.minusDays(1), BASE.minusDays(1).plusHours(3));
        Estancia ajena = service.create("9999 ZZZ", BASE.minusDays(2), BASE.minusDays(2));
        clear();

        Estancia leida = estanciaRepository.findById(historica.getId()).orElseThrow();
        assertThat(leida.getMatricula()).isEqualTo("1234 ABC");
        assertThat(leida.getHoraSalida()).isEqualTo(BASE.minusDays(1).plusHours(3));
        assertThat(estanciaRepository.existsById(ajena.getId())).isTrue();
    }

    @Test
    void createValidaEntrada() {
        registrar("1234 ABC", 1L);

        assertThatThrownBy(() -> service.create(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create("  ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create("1234 ABC", BASE, BASE.minusMinutes(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("La hora de salida no puede ser anterior a la hora de llegada");
        // Salida anterior a la llegada automática (reloj)
        assertThatThrownBy(() -> service.create("1234 ABC", null, BASE.minusMinutes(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(estanciaRepository.count()).isZero();
    }

    // ---------- lecturas ----------

    @Test
    void findByIdYFindAll() {
        registrar("1111 AAA", 1L);
        Estancia a = service.create("1111 AAA");
        Estancia b = service.create("2222 BBB", BASE.minusDays(1), BASE.minusDays(1).plusHours(1));
        clear();

        assertThat(service.findById(a.getId()).getMatricula()).isEqualTo("1111 AAA");
        assertThatThrownBy(() -> service.findById(9999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThat(service.findAll()).extracting(Estancia::getId).containsExactlyInAnyOrder(a.getId(), b.getId());
    }

    // ---------- update ----------

    @Test
    void updateCierraLaEstancia() {
        registrar("1234 ABC", 1L);
        Estancia e = service.create("1234 ABC");

        service.update(e.getId(), "1234 ABC", BASE, BASE.plusHours(4));
        clear();

        Estancia leida = estanciaRepository.findById(e.getId()).orElseThrow();
        assertThat(leida.getHoraSalida()).isEqualTo(BASE.plusHours(4));
        assertThat(estanciaRepository.existsByMatriculaIgnoreCaseAndHoraSalidaIsNull("1234 ABC")).isFalse();
    }

    @Test
    void updateCambiaFechasYMatricula() {
        Estancia e = service.create("1111 AAA", BASE.minusDays(1), BASE.minusDays(1).plusHours(1));

        service.update(e.getId(), " 2222 bbb ", BASE.minusDays(2), BASE.minusDays(2).plusHours(5));
        clear();

        Estancia leida = estanciaRepository.findById(e.getId()).orElseThrow();
        assertThat(leida.getMatricula()).isEqualTo("2222 BBB");
        assertThat(leida.getHoraLlegada()).isEqualTo(BASE.minusDays(2));
        assertThat(leida.getHoraSalida()).isEqualTo(BASE.minusDays(2).plusHours(5));
    }

    @Test
    void updateMantieneAbiertaLaPropiaEstancia() {
        registrar("1234 ABC", 1L);
        Estancia e = service.create("1234 ABC");

        service.update(e.getId(), "1234 abc", BASE.minusMinutes(30), null);
        clear();

        Estancia leida = estanciaRepository.findById(e.getId()).orElseThrow();
        assertThat(leida.getHoraLlegada()).isEqualTo(BASE.minusMinutes(30));
        assertThat(leida.getHoraSalida()).isNull();
    }

    @Test
    void updateRechazaSalidaAnteriorALlegadaYLlegadaNula() {
        registrar("1234 ABC", 1L);
        Estancia e = service.create("1234 ABC");

        assertThatThrownBy(() -> service.update(e.getId(), "1234 ABC", BASE, BASE.minusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("La hora de salida no puede ser anterior a la hora de llegada");
        assertThatThrownBy(() -> service.update(e.getId(), "1234 ABC", null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(e.getId(), " ", BASE, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(9999L, "1234 ABC", BASE, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateRechazaReabrirSiYaHayOtraEstanciaAbierta() {
        registrar("1234 ABC", 1L);
        Estancia cerrada = service.create("1234 ABC", BASE.minusDays(1), BASE.minusDays(1).plusHours(1));
        service.create("1234 ABC");

        assertThatThrownBy(() -> service.update(cerrada.getId(), "1234 ABC", BASE.minusDays(1), null))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void updateRechazaCambiarMatriculaAbiertaAUnaQueYaEstaDentro() {
        registrar("1111 AAA", 1L);
        registrar("2222 BBB", 1L);
        Estancia a = service.create("1111 AAA");
        service.create("2222 BBB");

        assertThatThrownBy(() -> service.update(a.getId(), "2222 bbb", BASE, null))
                .isInstanceOf(DuplicateResourceException.class);
        // Cerrándola sí se permite
        service.update(a.getId(), "2222 BBB", BASE, BASE.plusHours(1));
        clear();
        assertThat(estanciaRepository.findById(a.getId()).orElseThrow().getMatricula()).isEqualTo("2222 BBB");
    }

    // ---------- delete ----------

    @Test
    void deleteEliminaOLanza404() {
        registrar("1234 ABC", 1L);
        Estancia e = service.create("1234 ABC");

        service.delete(e.getId());
        clear();

        assertThat(estanciaRepository.existsById(e.getId())).isFalse();
        assertThatThrownBy(() -> service.delete(e.getId())).isInstanceOf(ResourceNotFoundException.class);
    }

    // ---------- coches dentro ----------

    @Test
    void obtenerCochesDentroGlobalOrdenadoPorLlegada() {
        registrar("1111 AAA", 1L);
        registrar("2222 BBB", 2L);
        Estancia segunda = service.create("2222 BBB", BASE.plusMinutes(10), null);
        Estancia primera = service.create("1111 AAA", BASE, null);
        service.create("3333 CCC", BASE.minusDays(1), BASE.minusDays(1).plusHours(1));
        clear();

        assertThat(service.obtenerCochesDentro())
                .extracting(Estancia::getId)
                .containsExactly(primera.getId(), segunda.getId());
    }

    @Test
    void obtenerCochesDentroDeUnProfesional() {
        // Médico 1 con dos coches: uno dentro y otro fuera
        registrar("1111 AAA", 1L);
        registrar("2222 BBB", 1L);
        // Médico 2 con un coche dentro
        registrar("3333 CCC", 2L);
        Estancia dentro = service.create("1111 AAA");
        service.create("2222 BBB", BASE.minusHours(5), BASE.minusHours(1));
        Estancia otroMedico = service.create("3333 CCC");
        clear();

        assertThat(service.obtenerCochesDentro(1L)).extracting(Estancia::getId).containsExactly(dentro.getId());
        assertThat(service.obtenerCochesDentro(2L)).extracting(Estancia::getId).containsExactly(otroMedico.getId());
        assertThat(service.obtenerCochesDentro(99L)).isEmpty();
        assertThatThrownBy(() -> service.obtenerCochesDentro(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void obtenerCochesDentroDeUnProfesionalOrdenaPorLlegada() {
        registrar("1111 AAA", 1L);
        registrar("2222 BBB", 1L);
        Estancia tarde = service.create("1111 AAA", BASE.plusMinutes(30), null);
        Estancia pronto = service.create("2222 BBB", BASE, null);
        clear();

        assertThat(service.obtenerCochesDentro(1L))
                .extracting(Estancia::getId)
                .containsExactly(pronto.getId(), tarde.getId());
    }

    // ---------- sale ----------

    @Test
    void saleFijaLaHoraDeSalidaSinDistinguirMayusculasNiEspacios() {
        registrar("1234 ABC", 1L);
        Estancia e = service.create("1234 ABC");
        clock.advance(Duration.ofHours(3));

        Estancia cerrada = service.sale("  1234 abc ");
        clear();

        assertThat(cerrada.getId()).isEqualTo(e.getId());
        Estancia leida = estanciaRepository.findById(e.getId()).orElseThrow();
        assertThat(leida.getHoraSalida()).isEqualTo(BASE.plusHours(3));
        assertThat(service.obtenerCochesDentro()).isEmpty();
    }

    @Test
    void saleFuncionaAunqueSeHayaBorradoLaMatriculaRegistrada() {
        registrar("1234 ABC", 1L);
        Estancia e = service.create("1234 ABC");
        matriculaRepository.delete(matriculaRepository.findByMatriculaIgnoreCase("1234 ABC").orElseThrow());
        matriculaRepository.flush();
        clock.advance(Duration.ofMinutes(45));

        service.sale("1234 ABC");
        clear();

        assertThat(estanciaRepository.findById(e.getId()).orElseThrow().getHoraSalida())
                .isEqualTo(BASE.plusMinutes(45));
    }

    @Test
    void saleSinEstarDentroOTrasSalirLanza404() {
        registrar("1234 ABC", 1L);

        assertThatThrownBy(() -> service.sale("1234 ABC")).isInstanceOf(ResourceNotFoundException.class);

        service.create("1234 ABC");
        clock.advance(Duration.ofHours(1));
        service.sale("1234 ABC");

        assertThatThrownBy(() -> service.sale("1234 ABC")).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.sale(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.sale(" ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void saleConRelojAnteriorALaLlegadaSeRechaza() {
        registrar("1234 ABC", 1L);
        service.create("1234 ABC", BASE.plusHours(1), null);

        assertThatThrownBy(() -> service.sale("1234 ABC"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("La hora de salida no puede ser anterior a la hora de llegada");
    }

    @Test
    void entrarSalirYVolverAEntrar() {
        registrar("1234 ABC", 1L);
        service.create("1234 ABC");
        clock.advance(Duration.ofHours(1));
        service.sale("1234 ABC");
        clock.advance(Duration.ofHours(1));

        Estancia segunda = service.create("1234 ABC");

        assertThat(segunda.getHoraLlegada()).isEqualTo(BASE.plusHours(2));
        assertThat(service.obtenerCochesDentro()).extracting(Estancia::getId).containsExactly(segunda.getId());
    }

    // ---------- historial ----------

    @Test
    void historialDeUnProfesionalOrdenadoDescendente() {
        registrar("1111 AAA", 1L);
        registrar("2222 BBB", 1L);
        registrar("3333 CCC", 2L);
        Estancia a1 = service.create("1111 AAA", BASE.minusDays(2), BASE.minusDays(2).plusHours(8));
        Estancia b1 = service.create("2222 BBB", BASE.minusDays(1), BASE.minusDays(1).plusHours(4));
        Estancia a2 = service.create("1111 AAA", BASE.minusHours(1), null);
        Estancia c1 = service.create("3333 CCC", BASE.minusHours(3), null);
        service.create("9999 ZZZ", BASE.minusDays(3), BASE.minusDays(3).plusHours(1));
        clear();

        assertThat(service.historialCochesPorProfesional(1L))
                .extracting(Estancia::getId)
                .containsExactly(a2.getId(), b1.getId(), a1.getId());
        assertThat(service.historialCochesPorProfesional(2L))
                .extracting(Estancia::getId)
                .containsExactly(c1.getId());
        assertThat(service.historialCochesPorProfesional(99L)).isEmpty();
        assertThatThrownBy(() -> service.historialCochesPorProfesional(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
