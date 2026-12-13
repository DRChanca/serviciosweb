package com.example.garaje.repository;

import com.example.garaje.model.Estancia;
import com.example.garaje.model.MatriculaRegistrada;
import jakarta.persistence.EntityManager;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
class GarajeDomainRepositoryTest {

    private static final LocalDateTime BASE = LocalDateTime.of(2026, 3, 10, 9, 0);

    @Autowired private MatriculaRegistradaRepository matriculaRepository;
    @Autowired private EstanciaRepository estanciaRepository;
    @Autowired private EntityManager em;

    // ---------- helpers ----------

    private void clear() {
        em.flush();
        em.clear();
    }

    @SuppressWarnings("unchecked")
    private List<String> columnas(String tabla) {
        return ((List<Object>) em.createNativeQuery(
                        "select lower(column_name) from information_schema.columns where lower(table_name) = :t")
                .setParameter("t", tabla).getResultList())
                .stream().map(Object::toString).toList();
    }

    /** Las excepciones de los callbacks JPA pueden llegar envueltas por Spring; se busca en la cadena de causas. */
    private static void assertRejectedWithIllegalArgument(ThrowingCallable call, String fragment) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).as("se esperaba una excepción").isNotNull();
        Throwable t = thrown;
        while (t != null && !(t instanceof IllegalArgumentException)) {
            t = t.getCause();
        }
        assertThat(t).as("cadena de causas de %s", thrown).isInstanceOf(IllegalArgumentException.class);
        assertThat(t.getMessage()).contains(fragment);
    }

    // ---------- esquema ----------

    @Test
    void lasTablasTienenExactamenteLasColumnasAcordadas() {
        assertThat(columnas("matriculas_registradas"))
                .containsExactlyInAnyOrder("id", "matricula", "profesional_id");
        assertThat(columnas("estancias"))
                .containsExactlyInAnyOrder("id", "matricula", "hora_llegada", "hora_salida");
    }

    // ---------- MatriculaRegistrada ----------

    @Test
    void matriculaSeNormalizaYSeBuscaSinDistinguirMayusculas() {
        MatriculaRegistrada m = matriculaRepository.saveAndFlush(new MatriculaRegistrada("  1234 abc ", 7L));
        clear();

        MatriculaRegistrada leida = matriculaRepository.findById(m.getId()).orElseThrow();
        assertThat(leida.getMatricula()).isEqualTo("1234 ABC");
        assertThat(leida.getProfesionalId()).isEqualTo(7L);

        assertThat(matriculaRepository.findByMatriculaIgnoreCase("1234 abc")).contains(leida);
        assertThat(matriculaRepository.existsByMatriculaIgnoreCase("1234 Abc")).isTrue();
        assertThat(matriculaRepository.existsByMatriculaIgnoreCase("9999 ZZZ")).isFalse();
        assertThat(matriculaRepository.findByMatriculaIgnoreCaseAndProfesionalId("1234 abc", 7L)).contains(leida);
        assertThat(matriculaRepository.findByMatriculaIgnoreCaseAndProfesionalId("1234 abc", 8L)).isEmpty();
    }

    @Test
    void normalizeMatriculaEsPublicaYToleraNull() {
        assertThat(MatriculaRegistrada.normalizeMatricula("  1234 abc ")).isEqualTo("1234 ABC");
        assertThat(MatriculaRegistrada.normalizeMatricula(null)).isNull();
    }

    @Test
    void matriculaEsUnicaAunqueCambieCapitalizacionOEspacios() {
        matriculaRepository.saveAndFlush(new MatriculaRegistrada("1234 abc", 1L));

        assertThatThrownBy(() -> matriculaRepository.saveAndFlush(new MatriculaRegistrada("  1234 ABC  ", 2L)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void unProfesionalPuedeTenerVariasMatriculas() {
        matriculaRepository.saveAndFlush(new MatriculaRegistrada("1111 AAA", 5L));
        matriculaRepository.saveAndFlush(new MatriculaRegistrada("2222 bbb", 5L));
        matriculaRepository.saveAndFlush(new MatriculaRegistrada("3333 CCC", 6L));
        clear();

        assertThat(matriculaRepository.findByProfesionalId(5L))
                .extracting(MatriculaRegistrada::getMatricula)
                .containsExactlyInAnyOrder("1111 AAA", "2222 BBB");
        assertThat(matriculaRepository.countByProfesionalId(5L)).isEqualTo(2);
        assertThat(matriculaRepository.countByProfesionalId(6L)).isEqualTo(1);
        assertThat(matriculaRepository.countByProfesionalId(99L)).isZero();
    }

    @Test
    void matriculaRegistradaInvalidaSeRechazaAlCrear() {
        assertRejectedWithIllegalArgument(
                () -> matriculaRepository.saveAndFlush(new MatriculaRegistrada(null, 1L)), "matricula");
        assertRejectedWithIllegalArgument(
                () -> matriculaRepository.saveAndFlush(new MatriculaRegistrada("   ", 1L)), "matricula");
        assertRejectedWithIllegalArgument(
                () -> matriculaRepository.saveAndFlush(new MatriculaRegistrada("1234 ABC", null)), "profesionalId");
    }

    @Test
    void matriculaEnBlancoSeRechazaAlActualizar() {
        MatriculaRegistrada m = matriculaRepository.saveAndFlush(new MatriculaRegistrada("1234 ABC", 1L));
        m.setMatricula("  ");
        assertRejectedWithIllegalArgument(() -> matriculaRepository.flush(), "matricula");
    }

    @Test
    void profesionalNuloSeRechazaAlActualizar() {
        MatriculaRegistrada m = matriculaRepository.saveAndFlush(new MatriculaRegistrada("1234 ABC", 1L));
        m.setProfesionalId(null);
        assertRejectedWithIllegalArgument(() -> matriculaRepository.flush(), "profesionalId");
    }

    @Test
    void cambiarMatriculaLaNormalizaAlActualizar() {
        MatriculaRegistrada m = matriculaRepository.saveAndFlush(new MatriculaRegistrada("1234 ABC", 1L));
        m.setMatricula(" 5678 xyz ");
        matriculaRepository.flush();
        clear();
        assertThat(matriculaRepository.findById(m.getId()).orElseThrow().getMatricula()).isEqualTo("5678 XYZ");
    }

    // ---------- Estancia ----------

    @Test
    void estanciaSeNormalizaYSeCreaConElCocheDentro() {
        Estancia e = estanciaRepository.saveAndFlush(new Estancia("  1234 abc ", BASE));
        clear();

        Estancia leida = estanciaRepository.findById(e.getId()).orElseThrow();
        assertThat(leida.getMatricula()).isEqualTo("1234 ABC");
        assertThat(leida.getHoraLlegada()).isEqualTo(BASE);
        assertThat(leida.getHoraSalida()).isNull();
    }

    @Test
    void consultaDeCochesActualmenteDentro() {
        Estancia segunda = estanciaRepository.saveAndFlush(new Estancia("2222 BBB", BASE.plusHours(1)));
        Estancia primera = estanciaRepository.saveAndFlush(new Estancia("1111 aaa", BASE));
        estanciaRepository.saveAndFlush(new Estancia("3333 CCC", BASE.minusDays(1), BASE.minusDays(1).plusHours(2)));
        clear();

        assertThat(estanciaRepository.findByHoraSalidaIsNullOrderByHoraLlegadaAsc())
                .extracting(Estancia::getId)
                .containsExactly(primera.getId(), segunda.getId());
        assertThat(estanciaRepository.countByHoraSalidaIsNull()).isEqualTo(2);
        assertThat(estanciaRepository.existsByMatriculaIgnoreCaseAndHoraSalidaIsNull("1111 AAA")).isTrue();
        assertThat(estanciaRepository.existsByMatriculaIgnoreCaseAndHoraSalidaIsNull("3333 ccc")).isFalse();
        assertThat(estanciaRepository.findByMatriculaIgnoreCaseAndHoraSalidaIsNull("2222 bbb"))
                .map(Estancia::getId).contains(segunda.getId());
        assertThat(estanciaRepository.findByMatriculaIgnoreCaseAndHoraSalidaIsNull("3333 CCC")).isEmpty();
    }

    @Test
    void cerrarEstanciaYConsultarHistorico() {
        Estancia e = estanciaRepository.saveAndFlush(new Estancia("1234 ABC", BASE));
        clear();

        Estancia abierta = estanciaRepository.findByMatriculaIgnoreCaseAndHoraSalidaIsNull("1234 abc").orElseThrow();
        abierta.setHoraSalida(BASE.plusHours(3));
        estanciaRepository.flush();
        clear();

        assertThat(estanciaRepository.existsByMatriculaIgnoreCaseAndHoraSalidaIsNull("1234 ABC")).isFalse();
        assertThat(estanciaRepository.countByHoraSalidaIsNull()).isZero();
        assertThat(estanciaRepository.findByHoraSalidaIsNotNullOrderByHoraLlegadaDesc())
                .singleElement()
                .satisfies(cerrada -> {
                    assertThat(cerrada.getId()).isEqualTo(e.getId());
                    assertThat(cerrada.getHoraSalida()).isEqualTo(BASE.plusHours(3));
                });
    }

    @Test
    void variasEstanciasEnElHistoricoDeUnaMismaMatricula() {
        Estancia lunes = estanciaRepository.saveAndFlush(new Estancia("1234 ABC", BASE, BASE.plusHours(8)));
        Estancia martes = estanciaRepository.saveAndFlush(
                new Estancia("1234 abc", BASE.plusDays(1), BASE.plusDays(1).plusHours(8)));
        Estancia miercoles = estanciaRepository.saveAndFlush(new Estancia(" 1234 ABC ", BASE.plusDays(2)));
        Estancia otra = estanciaRepository.saveAndFlush(new Estancia("9999 ZZZ", BASE.plusDays(1).plusHours(1),
                BASE.plusDays(1).plusHours(2)));
        clear();

        assertThat(estanciaRepository.findByMatriculaIgnoreCaseOrderByHoraLlegadaDesc("1234 abc"))
                .extracting(Estancia::getId)
                .containsExactly(miercoles.getId(), martes.getId(), lunes.getId());
        assertThat(estanciaRepository.findByHoraSalidaIsNotNullOrderByHoraLlegadaDesc())
                .extracting(Estancia::getId)
                .containsExactly(otra.getId(), martes.getId(), lunes.getId());
        assertThat(estanciaRepository.findByHoraLlegadaBetweenOrderByHoraLlegadaAsc(
                        BASE.plusDays(1), BASE.plusDays(2)))
                .extracting(Estancia::getId)
                .containsExactly(martes.getId(), otra.getId(), miercoles.getId());
        assertThat(estanciaRepository.findByHoraLlegadaBetweenOrderByHoraLlegadaAsc(
                        BASE.minusDays(10), BASE.minusDays(1)))
                .isEmpty();
    }

    @Test
    void borrarMatriculaRegistradaNoAfectaAlHistoricoDeEstancias() {
        MatriculaRegistrada m = matriculaRepository.saveAndFlush(new MatriculaRegistrada("1234 ABC", 1L));
        Estancia cerrada = estanciaRepository.saveAndFlush(new Estancia("1234 ABC", BASE, BASE.plusHours(2)));
        Estancia abierta = estanciaRepository.saveAndFlush(new Estancia("1234 abc", BASE.plusDays(1)));
        clear();

        matriculaRepository.deleteById(m.getId());
        matriculaRepository.flush();
        clear();

        assertThat(matriculaRepository.existsByMatriculaIgnoreCase("1234 ABC")).isFalse();
        assertThat(estanciaRepository.findByMatriculaIgnoreCaseOrderByHoraLlegadaDesc("1234 ABC"))
                .extracting(Estancia::getId, Estancia::getMatricula)
                .containsExactly(
                        tuple(abierta.getId(), "1234 ABC"),
                        tuple(cerrada.getId(), "1234 ABC"));
        assertThat(estanciaRepository.existsByMatriculaIgnoreCaseAndHoraSalidaIsNull("1234 ABC")).isTrue();
    }

    @Test
    void cochesDentroDeVariasMatriculasEnLote() {
        Estancia tarde = estanciaRepository.saveAndFlush(new Estancia("2222 BBB", BASE.plusHours(2)));
        Estancia pronto = estanciaRepository.saveAndFlush(new Estancia("1111 AAA", BASE));
        estanciaRepository.saveAndFlush(new Estancia("1111 AAA", BASE.minusDays(1), BASE.minusDays(1).plusHours(1)));
        estanciaRepository.saveAndFlush(new Estancia("3333 CCC", BASE.plusHours(1)));
        estanciaRepository.saveAndFlush(new Estancia("4444 DDD", BASE.minusHours(1), BASE));
        clear();

        assertThat(estanciaRepository.findByMatriculaInAndHoraSalidaIsNullOrderByHoraLlegadaAsc(
                        List.of("1111 AAA", "2222 BBB", "4444 DDD")))
                .extracting(Estancia::getId)
                .containsExactly(pronto.getId(), tarde.getId());
        assertThat(estanciaRepository.findByMatriculaInAndHoraSalidaIsNullOrderByHoraLlegadaAsc(List.of("4444 DDD")))
                .isEmpty();
        assertThat(estanciaRepository.findByMatriculaInAndHoraSalidaIsNullOrderByHoraLlegadaAsc(List.of("9999 ZZZ")))
                .isEmpty();
    }

    @Test
    void historicoDeVariasMatriculasEnLoteOrdenadoDescendente() {
        Estancia a1 = estanciaRepository.saveAndFlush(new Estancia("1111 AAA", BASE, BASE.plusHours(1)));
        Estancia b1 = estanciaRepository.saveAndFlush(new Estancia("2222 BBB", BASE.plusHours(2), BASE.plusHours(3)));
        Estancia a2 = estanciaRepository.saveAndFlush(new Estancia("1111 AAA", BASE.plusDays(1)));
        Estancia b2 = estanciaRepository.saveAndFlush(new Estancia("2222 BBB", BASE.plusDays(1).plusHours(1)));
        estanciaRepository.saveAndFlush(new Estancia("3333 CCC", BASE.plusDays(2)));
        clear();

        assertThat(estanciaRepository.findByMatriculaInOrderByHoraLlegadaDesc(List.of("1111 AAA", "2222 BBB")))
                .extracting(Estancia::getId)
                .containsExactly(b2.getId(), a2.getId(), b1.getId(), a1.getId());
        assertThat(estanciaRepository.findByMatriculaInOrderByHoraLlegadaDesc(List.of("1111 AAA")))
                .extracting(Estancia::getId)
                .containsExactly(a2.getId(), a1.getId());
        assertThat(estanciaRepository.findByMatriculaInOrderByHoraLlegadaDesc(List.of("9999 ZZZ"))).isEmpty();
    }

    @Test
    void estanciaInvalidaSeRechazaAlCrear() {
        assertRejectedWithIllegalArgument(() -> estanciaRepository.saveAndFlush(new Estancia(null, BASE)), "matricula");
        assertRejectedWithIllegalArgument(() -> estanciaRepository.saveAndFlush(new Estancia("  ", BASE)), "matricula");
        assertRejectedWithIllegalArgument(
                () -> estanciaRepository.saveAndFlush(new Estancia("1234 ABC", null)), "horaLlegada");
        assertRejectedWithIllegalArgument(
                () -> estanciaRepository.saveAndFlush(new Estancia("1234 ABC", BASE, BASE.minusMinutes(1))),
                "La hora de salida no puede ser anterior a la hora de llegada");
    }

    @Test
    void salidaIgualALlegadaEsValida() {
        Estancia e = estanciaRepository.saveAndFlush(new Estancia("1234 ABC", BASE, BASE));
        assertThat(e.getId()).isNotNull();
    }

    @Test
    void salidaAnteriorALlegadaSeRechazaAlActualizar() {
        Estancia e = estanciaRepository.saveAndFlush(new Estancia("1234 ABC", BASE));
        e.setHoraSalida(BASE.minusHours(1));
        assertRejectedWithIllegalArgument(() -> estanciaRepository.flush(),
                "La hora de salida no puede ser anterior a la hora de llegada");
    }

    @Test
    void matriculaEnBlancoDeEstanciaSeRechazaAlActualizar() {
        Estancia e = estanciaRepository.saveAndFlush(new Estancia("1234 ABC", BASE));
        e.setMatricula(" ");
        assertRejectedWithIllegalArgument(() -> estanciaRepository.flush(), "matricula");
    }

    @Test
    void llegadaNulaSeRechazaAlActualizar() {
        Estancia e = estanciaRepository.saveAndFlush(new Estancia("1234 ABC", BASE));
        e.setHoraLlegada(null);
        assertRejectedWithIllegalArgument(() -> estanciaRepository.flush(), "horaLlegada");
    }
}
