package com.example.clinica.repository;

import com.example.clinica.model.Cita;
import com.example.clinica.model.Enfermero;
import com.example.clinica.model.EstadoTratamiento;
import com.example.clinica.model.Medico;
import com.example.clinica.model.Nomina;
import com.example.clinica.model.Paciente;
import com.example.clinica.model.Profesional;
import com.example.clinica.model.Rol;
import com.example.clinica.model.Tratamiento;
import com.example.clinica.model.Usuario;
import jakarta.persistence.EntityManager;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

@DataJpaTest
class ClinicaDomainRepositoryTest {

    private static final LocalDateTime BASE = LocalDateTime.of(2026, 3, 10, 9, 0);

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private PacienteRepository pacienteRepository;
    @Autowired private ProfesionalRepository profesionalRepository;
    @Autowired private MedicoRepository medicoRepository;
    @Autowired private EnfermeroRepository enfermeroRepository;
    @Autowired private NominaRepository nominaRepository;
    @Autowired private TratamientoRepository tratamientoRepository;
    @Autowired private CitaRepository citaRepository;
    @Autowired private EntityManager em;

    private Paciente paciente;
    /** Médico referenciado como {@link Profesional} para ejercitar las relaciones polimórficas. */
    private Profesional profesional;
    private Enfermero enfermero;

    @BeforeEach
    void setUp() {
        paciente = pacienteRepository.saveAndFlush(new Paciente("  Laura Pérez  ", usuario("laura", Rol.PACIENTE)));
        profesional = profesionalRepository.saveAndFlush(
                new Medico(" Dr. Martín Ruiz ", usuario("martin", Rol.MEDICO), "  COL-28/1234  "));
        enfermero = enfermeroRepository.saveAndFlush(
                new Enfermero(" Enf. Sara Gil ", usuario("sara", Rol.ENFERMERO)));
    }

    // ---------- helpers ----------

    private Usuario usuario(String username, Rol rol) {
        return usuarioRepository.saveAndFlush(new Usuario(username, "$2a$10$hash", rol));
    }

    /** Las relaciones {@code @ManyToOne(LAZY)} devuelven un proxy de {@link Profesional}; se resuelve la subclase real. */
    private static Object real(Profesional p) {
        return Hibernate.unproxy(p);
    }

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

    // ---------- Esquema exacto ----------

    @Test
    void lasTablasTienenExactamenteLasColumnasAprobadas() {
        assertThat(columnas("usuarios")).containsExactlyInAnyOrder("id", "username", "password", "rol");
        assertThat(columnas("pacientes")).containsExactlyInAnyOrder("id", "nombre", "usuario_id");
        assertThat(columnas("profesionales")).containsExactlyInAnyOrder("id", "nombre", "usuario_id");
        assertThat(columnas("medicos")).containsExactlyInAnyOrder("id", "numero_registro");
        assertThat(columnas("enfermeros")).containsExactlyInAnyOrder("id");
        assertThat(columnas("nominas")).containsExactlyInAnyOrder("id", "dinero_al_mes", "profesional_id");
        assertThat(columnas("tratamientos"))
                .containsExactlyInAnyOrder("id", "nombre", "profesional_id", "paciente_id", "estado");
        assertThat(columnas("citas")).containsExactlyInAnyOrder("id", "profesional_id", "paciente_id", "fecha");
    }

    @Test
    void enumeradosTienenSoloLosValoresAprobados() {
        assertThat(Rol.values()).containsExactly(Rol.PACIENTE, Rol.MEDICO, Rol.ENFERMERO);
        assertThat(EstadoTratamiento.values())
                .containsExactly(EstadoTratamiento.FINALIZADO, EstadoTratamiento.EN_CURSO, EstadoTratamiento.PARADO);
    }

    @Test
    void profesionalEsAbstractoYMedicoYEnfermeroHeredanDeEl() {
        assertThat(Modifier.isAbstract(Profesional.class.getModifiers())).isTrue();
        assertThat(Profesional.class).isAssignableFrom(Medico.class);
        assertThat(Profesional.class).isAssignableFrom(Enfermero.class);
    }

    // ---------- Límite de coches (polimorfismo) ----------

    @Test
    void limiteDeCochesEsPolimorfico() {
        Profesional medico = new Medico("M", null, "R-1");
        Profesional enf = new Enfermero("E", null);

        assertThat(medico.getMaxCoches()).isEqualTo(2).isEqualTo(Medico.MAX_COCHES);
        assertThat(medico.puedeMeterMasCoches(0)).isTrue();
        assertThat(medico.puedeMeterMasCoches(1)).isTrue();
        assertThat(medico.puedeMeterMasCoches(2)).isFalse();

        assertThat(enf.getMaxCoches()).isEqualTo(1).isEqualTo(Enfermero.MAX_COCHES);
        assertThat(enf.puedeMeterMasCoches(0)).isTrue();
        assertThat(enf.puedeMeterMasCoches(1)).isFalse();
    }

    @Test
    void cochesActualesNegativosSeRechazan() {
        for (Profesional p : List.<Profesional>of(new Medico("M", null, "R-1"), new Enfermero("E", null))) {
            assertThatThrownBy(() -> p.puedeMeterMasCoches(-1))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("El número de coches actuales no puede ser negativo");
        }
    }

    @Test
    void limiteDeCochesSeConservaTrasCargarPolimorficamente() {
        clear();
        Profesional medico = profesionalRepository.findById(profesional.getId()).orElseThrow();
        Profesional enf = profesionalRepository.findById(enfermero.getId()).orElseThrow();
        assertThat(medico.getMaxCoches()).isEqualTo(2);
        assertThat(enf.getMaxCoches()).isEqualTo(1);
        assertThat(medico.puedeMeterMasCoches(1)).isTrue();
        assertThat(enf.puedeMeterMasCoches(1)).isFalse();
    }

    // ---------- Usuario ----------

    @Test
    void usuarioSePersisteConUsernameNormalizadoYRolComoTexto() {
        Usuario u = usuario("  PePe  ", Rol.MEDICO);
        Usuario e = usuario("enfe", Rol.ENFERMERO);
        clear();
        Usuario leido = usuarioRepository.findById(u.getId()).orElseThrow();
        assertThat(leido.getUsername()).isEqualTo("pepe");
        assertThat(leido.getRol()).isEqualTo(Rol.MEDICO);
        Object rolEnBd = em.createNativeQuery("select rol from usuarios where id = :id")
                .setParameter("id", u.getId()).getSingleResult();
        assertThat(rolEnBd).hasToString("MEDICO");
        Object rolEnfEnBd = em.createNativeQuery("select rol from usuarios where id = :id")
                .setParameter("id", e.getId()).getSingleResult();
        assertThat(rolEnfEnBd).hasToString("ENFERMERO");

        assertThat(usuarioRepository.findByUsernameIgnoreCase("PEPE")).isPresent();
        assertThat(usuarioRepository.existsByUsernameIgnoreCase("Laura")).isTrue();
        assertThat(usuarioRepository.existsByUsernameIgnoreCase("nadie")).isFalse();
    }

    @Test
    void usernameEsUnicoInclusoConDistintasMayusculas() {
        assertThatThrownBy(() -> usuarioRepository.saveAndFlush(new Usuario("LAURA", "$2a$10$otro", Rol.PACIENTE)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void usernameEnBlancoSeRechaza() {
        assertRejectedWithIllegalArgument(
                () -> usuarioRepository.saveAndFlush(new Usuario("   ", "$2a$10$hash", Rol.PACIENTE)), "username");
    }

    @Test
    void usuarioSinPasswordOSinRolViolaIntegridad() {
        assertThatThrownBy(() -> usuarioRepository.saveAndFlush(new Usuario("sinpass", null, Rol.PACIENTE)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> usuarioRepository.saveAndFlush(new Usuario("sinrol", "$2a$10$hash", null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- Paciente / Profesional (Medico, Enfermero) ----------

    @Test
    void pacienteMedicoYEnfermeroSePersistenNormalizados() {
        clear();
        Paciente p = pacienteRepository.findById(paciente.getId()).orElseThrow();
        assertThat(p.getNombre()).isEqualTo("Laura Pérez");
        assertThat(p.getUsuario().getUsername()).isEqualTo("laura");

        Profesional pr = profesionalRepository.findById(profesional.getId()).orElseThrow();
        assertThat(pr).isInstanceOf(Medico.class);
        assertThat(pr.getNombre()).isEqualTo("Dr. Martín Ruiz");
        assertThat(((Medico) pr).getNumeroRegistro()).isEqualTo("COL-28/1234");
        assertThat(pr.getUsuario().getRol()).isEqualTo(Rol.MEDICO);

        Profesional en = profesionalRepository.findById(enfermero.getId()).orElseThrow();
        assertThat(en).isInstanceOf(Enfermero.class);
        assertThat(en.getNombre()).isEqualTo("Enf. Sara Gil");
        assertThat(en.getUsuario().getRol()).isEqualTo(Rol.ENFERMERO);

        Object numeroEnBd = em.createNativeQuery("select numero_registro from medicos where id = :id")
                .setParameter("id", profesional.getId()).getSingleResult();
        assertThat(numeroEnBd).hasToString("COL-28/1234");
        Object filasEnfermero = em.createNativeQuery("select count(*) from enfermeros where id = :id")
                .setParameter("id", enfermero.getId()).getSingleResult();
        assertThat(((Number) filasEnfermero).longValue()).isEqualTo(1L);
    }

    @Test
    void numeroRegistroSoloSeRecortaSinCambiarMayusculas() {
        Medico m = medicoRepository.saveAndFlush(new Medico("Dra. Ana", null, "  abc-Xyz-9  "));
        clear();
        assertThat(medicoRepository.findById(m.getId()).orElseThrow().getNumeroRegistro()).isEqualTo("abc-Xyz-9");
    }

    @Test
    void consultasPolimorficasDeProfesional() {
        clear();
        assertThat(profesionalRepository.findAll())
                .extracting(Profesional::getId).containsExactlyInAnyOrder(profesional.getId(), enfermero.getId());
        assertThat(profesionalRepository.findAll())
                .hasAtLeastOneElementOfType(Medico.class).hasAtLeastOneElementOfType(Enfermero.class);
        assertThat(profesionalRepository.count()).isEqualTo(2);
        assertThat(medicoRepository.count()).isEqualTo(1);
        assertThat(enfermeroRepository.count()).isEqualTo(1);
    }

    @Test
    void consultasDerivadasDePacienteYProfesional() {
        Long uidPaciente = paciente.getUsuario().getId();
        Long uidMedico = profesional.getUsuario().getId();
        Long uidEnfermero = enfermero.getUsuario().getId();

        assertThat(pacienteRepository.findByUsuarioId(uidPaciente)).contains(paciente);
        assertThat(pacienteRepository.existsByUsuarioId(uidPaciente)).isTrue();
        assertThat(pacienteRepository.existsByUsuarioId(uidMedico)).isFalse();
        assertThat(pacienteRepository.findByUsuarioId(-1L)).isEmpty();
        assertThat(pacienteRepository.findByNombreContainingIgnoreCase("PÉREZ")).containsExactly(paciente);
        assertThat(pacienteRepository.findByNombreContainingIgnoreCase("zzz")).isEmpty();

        assertThat(profesionalRepository.findByUsuarioId(uidMedico)).contains(profesional);
        assertThat(profesionalRepository.findByUsuarioId(uidEnfermero)).contains(enfermero);
        assertThat(profesionalRepository.existsByUsuarioId(uidMedico)).isTrue();
        assertThat(profesionalRepository.existsByUsuarioId(uidEnfermero)).isTrue();
        assertThat(profesionalRepository.existsByUsuarioId(uidPaciente)).isFalse();
        assertThat(profesionalRepository.findByNombreContainingIgnoreCase("martín")).containsExactly(profesional);
        assertThat(profesionalRepository.findByNombreContainingIgnoreCase("SARA")).containsExactly(enfermero);
    }

    @Test
    void consultasDerivadasDeMedico() {
        Long uidMedico = profesional.getUsuario().getId();
        assertThat(medicoRepository.findByUsuarioId(uidMedico)).contains((Medico) profesional);
        assertThat(medicoRepository.findByUsuarioId(enfermero.getUsuario().getId())).isEmpty();
        assertThat(medicoRepository.findByNumeroRegistro("COL-28/1234")).contains((Medico) profesional);
        assertThat(medicoRepository.findByNumeroRegistro("col-28/1234")).isEmpty();
        assertThat(medicoRepository.existsByNumeroRegistro("COL-28/1234")).isTrue();
        assertThat(medicoRepository.existsByNumeroRegistro("NO-EXISTE")).isFalse();
        assertThat(medicoRepository.findByNombreContainingIgnoreCase("MARTÍN")).containsExactly((Medico) profesional);
        assertThat(medicoRepository.findByNombreContainingIgnoreCase("sara")).isEmpty();
    }

    @Test
    void consultasDerivadasDeEnfermero() {
        assertThat(enfermeroRepository.findByUsuarioId(enfermero.getUsuario().getId())).contains(enfermero);
        assertThat(enfermeroRepository.findByUsuarioId(profesional.getUsuario().getId())).isEmpty();
        assertThat(enfermeroRepository.findByNombreContainingIgnoreCase("gil")).containsExactly(enfermero);
        assertThat(enfermeroRepository.findByNombreContainingIgnoreCase("martín")).isEmpty();
    }

    @Test
    void pacientesYProfesionalesSinUsuarioPuedenSerVarios() {
        pacienteRepository.saveAndFlush(new Paciente("Sin cuenta 1", null));
        pacienteRepository.saveAndFlush(new Paciente("Sin cuenta 2", null));
        profesionalRepository.saveAndFlush(new Medico("Sin cuenta A", null, "R-A"));
        profesionalRepository.saveAndFlush(new Enfermero("Sin cuenta B", null));
        enfermeroRepository.saveAndFlush(new Enfermero("Sin cuenta C", null));

        assertThat(pacienteRepository.findByNombreContainingIgnoreCase("sin cuenta")).hasSize(2);
        assertThat(profesionalRepository.findByNombreContainingIgnoreCase("sin cuenta")).hasSize(3);
        assertThat(medicoRepository.findByNombreContainingIgnoreCase("sin cuenta")).hasSize(1);
        assertThat(enfermeroRepository.findByNombreContainingIgnoreCase("sin cuenta")).hasSize(2);
    }

    @Test
    void usuarioIdEsUnicoEnPacientes() {
        Paciente duplicado = new Paciente("Otro", paciente.getUsuario());
        assertThatThrownBy(() -> pacienteRepository.saveAndFlush(duplicado))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void usuarioIdEsUnicoEnProfesionalesAunqueSeanDeDistintoTipo() {
        Enfermero duplicado = new Enfermero("Otro", profesional.getUsuario());
        assertThatThrownBy(() -> enfermeroRepository.saveAndFlush(duplicado))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void usuarioIdEsUnicoEntreMedicos() {
        Medico duplicado = new Medico("Otro", profesional.getUsuario(), "R-OTRO");
        assertThatThrownBy(() -> medicoRepository.saveAndFlush(duplicado))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void nombreEnBlancoSeRechaza() {
        assertRejectedWithIllegalArgument(() -> pacienteRepository.saveAndFlush(new Paciente("   ", null)), "nombre");
        assertRejectedWithIllegalArgument(
                () -> medicoRepository.saveAndFlush(new Medico(null, null, "R-1")), "nombre");
        assertRejectedWithIllegalArgument(() -> enfermeroRepository.saveAndFlush(new Enfermero(" ", null)), "nombre");
    }

    @Test
    void nombreEnBlancoSeRechazaTambienAlActualizar() {
        paciente.setNombre(" ");
        assertRejectedWithIllegalArgument(() -> pacienteRepository.flush(), "nombre");
    }

    @Test
    void nombreDeProfesionalEnBlancoSeRechazaAlActualizar() {
        enfermero.setNombre("  ");
        assertRejectedWithIllegalArgument(() -> enfermeroRepository.flush(), "nombre del profesional");
    }

    @Test
    void numeroRegistroObligatorioAlCrear() {
        assertRejectedWithIllegalArgument(
                () -> medicoRepository.saveAndFlush(new Medico("Dr. X", null, null)), "número de registro");
        assertRejectedWithIllegalArgument(
                () -> medicoRepository.saveAndFlush(new Medico("Dr. Y", null, "   ")), "número de registro");
    }

    @Test
    void numeroRegistroEnBlancoSeRechazaAlActualizar() {
        ((Medico) profesional).setNumeroRegistro(" ");
        assertRejectedWithIllegalArgument(() -> medicoRepository.flush(), "número de registro");
    }

    @Test
    void numeroRegistroSeRecortaAlActualizar() {
        Medico medico = (Medico) profesional;
        medico.setNumeroRegistro("  NUEVO-1  ");
        medicoRepository.flush();
        clear();
        assertThat(medicoRepository.findById(medico.getId()).orElseThrow().getNumeroRegistro()).isEqualTo("NUEVO-1");
    }

    @Test
    void numeroRegistroEsUnicoAlCrear() {
        assertThatThrownBy(() -> medicoRepository.saveAndFlush(new Medico("Dr. Copia", null, " COL-28/1234 ")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void numeroRegistroEsUnicoAlActualizar() {
        Medico otro = medicoRepository.saveAndFlush(new Medico("Dra. Otra", null, "COL-99"));
        otro.setNumeroRegistro("COL-28/1234");
        assertThatThrownBy(() -> medicoRepository.flush()).isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- Nomina ----------

    @Test
    void nominasPersistenYSeConsultanPorProfesional() {
        Profesional otro = enfermero;
        Nomina n1 = nominaRepository.saveAndFlush(new Nomina(new BigDecimal("2500.50"), profesional));
        Nomina n2 = nominaRepository.saveAndFlush(new Nomina(new BigDecimal("2600.00"), profesional));
        nominaRepository.saveAndFlush(new Nomina(BigDecimal.ZERO, otro));
        clear();

        assertThat(nominaRepository.findByProfesionalId(profesional.getId()))
                .extracting(Nomina::getId).containsExactlyInAnyOrder(n1.getId(), n2.getId());
        Nomina leida = nominaRepository.findById(n1.getId()).orElseThrow();
        assertThat(leida.getDineroAlMes()).isEqualByComparingTo("2500.50");
        assertThat(leida.getProfesional().getId()).isEqualTo(profesional.getId());
        assertThat(nominaRepository.findByProfesionalId(otro.getId())).hasSize(1);
        assertThat(real(nominaRepository.findByProfesionalId(otro.getId()).getFirst().getProfesional()))
                .isInstanceOf(Enfermero.class);
        assertThat(real(leida.getProfesional())).isInstanceOf(Medico.class);
    }

    @Test
    void nominaConDineroNegativoSeRechaza() {
        assertRejectedWithIllegalArgument(
                () -> nominaRepository.saveAndFlush(new Nomina(new BigDecimal("-0.01"), profesional)), "negativo");
    }

    @Test
    void nominaSinDineroSeRechaza() {
        assertRejectedWithIllegalArgument(
                () -> nominaRepository.saveAndFlush(new Nomina(null, profesional)), "dineroAlMes");
    }

    @Test
    void nominaSinProfesionalViolaIntegridad() {
        assertThatThrownBy(() -> nominaRepository.saveAndFlush(new Nomina(new BigDecimal("1000"), null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- Tratamiento ----------

    @Test
    void tratamientosConLosTresEstadosYConsultasDerivadas() {
        Paciente otroPaciente = pacienteRepository.saveAndFlush(new Paciente("Otro paciente", null));
        Tratamiento enCurso = tratamientoRepository.saveAndFlush(new Tratamiento(" Fisioterapia ", profesional, paciente));
        Tratamiento parado = new Tratamiento("Rehabilitación", profesional, paciente);
        parado.setEstado(EstadoTratamiento.PARADO);
        parado = tratamientoRepository.saveAndFlush(parado);
        Tratamiento finalizado = new Tratamiento("Ortodoncia", profesional, otroPaciente);
        finalizado.setEstado(EstadoTratamiento.FINALIZADO);
        finalizado = tratamientoRepository.saveAndFlush(finalizado);
        clear();

        Tratamiento leido = tratamientoRepository.findById(enCurso.getId()).orElseThrow();
        assertThat(real(leido.getProfesional())).isInstanceOf(Medico.class);
        assertThat(leido.getNombre()).isEqualTo("Fisioterapia");
        assertThat(leido.getEstado()).isEqualTo(EstadoTratamiento.EN_CURSO); // valor por defecto
        assertThat(leido.getPaciente().getId()).isEqualTo(paciente.getId());
        assertThat(leido.getProfesional().getId()).isEqualTo(profesional.getId());

        Object estadoEnBd = em.createNativeQuery("select estado from tratamientos where id = :id")
                .setParameter("id", finalizado.getId()).getSingleResult();
        assertThat(estadoEnBd).hasToString("FINALIZADO");

        assertThat(tratamientoRepository.findByPacienteId(paciente.getId()))
                .extracting(Tratamiento::getId).containsExactlyInAnyOrder(enCurso.getId(), parado.getId());
        assertThat(tratamientoRepository.findByProfesionalId(profesional.getId())).hasSize(3);
        assertThat(tratamientoRepository.findByPacienteIdAndEstado(paciente.getId(), EstadoTratamiento.PARADO))
                .extracting(Tratamiento::getId).containsExactly(parado.getId());
        assertThat(tratamientoRepository.findByPacienteIdAndEstado(paciente.getId(), EstadoTratamiento.FINALIZADO))
                .isEmpty();
        for (EstadoTratamiento estado : EstadoTratamiento.values()) {
            assertThat(tratamientoRepository.findByEstado(estado)).as(estado.name()).hasSize(1);
        }
    }

    @Test
    void tratamientoSinEstadoTomaEnCursoPorDefecto() {
        Tratamiento sinEstado = new Tratamiento("X", profesional, paciente);
        sinEstado.setEstado(null);
        Tratamiento guardado = tratamientoRepository.saveAndFlush(sinEstado);
        assertThat(guardado.getEstado()).isEqualTo(EstadoTratamiento.EN_CURSO);
    }

    @Test
    void tratamientosFuncionanConEnfermero() {
        Tratamiento t = tratamientoRepository.saveAndFlush(new Tratamiento("Curas", enfermero, paciente));
        clear();
        Tratamiento leido = tratamientoRepository.findById(t.getId()).orElseThrow();
        assertThat(real(leido.getProfesional())).isInstanceOf(Enfermero.class);
        assertThat(leido.getProfesional().getId()).isEqualTo(enfermero.getId());
        assertThat(tratamientoRepository.findByProfesionalId(enfermero.getId()))
                .extracting(Tratamiento::getId).containsExactly(t.getId());
        assertThat(tratamientoRepository.findByProfesionalId(profesional.getId())).isEmpty();
    }

    @Test
    void tratamientoSinNombreSeRechaza() {
        assertRejectedWithIllegalArgument(
                () -> tratamientoRepository.saveAndFlush(new Tratamiento("", profesional, paciente)), "nombre");
    }

    @Test
    void tratamientoSinPacienteOSinProfesionalViolaIntegridad() {
        assertThatThrownBy(() -> tratamientoRepository.saveAndFlush(new Tratamiento("X", profesional, null)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> tratamientoRepository.saveAndFlush(new Tratamiento("X", null, paciente)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- Cita ----------

    @Test
    void citasPersistenConFechaYSeConsultanOrdenadas() {
        Profesional otro = enfermero;
        Cita tarde = citaRepository.saveAndFlush(new Cita(profesional, paciente, BASE.plusHours(5)));
        Cita temprano = citaRepository.saveAndFlush(new Cita(profesional, paciente, BASE));
        Cita otroDia = citaRepository.saveAndFlush(new Cita(profesional, paciente, BASE.plusDays(1)));
        Cita deOtro = citaRepository.saveAndFlush(new Cita(otro, paciente, BASE.plusHours(1)));
        clear();

        Cita leida = citaRepository.findById(temprano.getId()).orElseThrow();
        assertThat(leida.getFecha()).isEqualTo(BASE);
        assertThat(leida.getPaciente().getId()).isEqualTo(paciente.getId());
        assertThat(leida.getProfesional().getId()).isEqualTo(profesional.getId());
        assertThat(real(leida.getProfesional())).isInstanceOf(Medico.class);
        Cita leidaEnf = citaRepository.findById(deOtro.getId()).orElseThrow();
        assertThat(real(leidaEnf.getProfesional())).isInstanceOf(Enfermero.class);
        assertThat(leidaEnf.getProfesional().getMaxCoches()).isEqualTo(1);
        assertThat(citaRepository.findByProfesionalIdOrderByFechaAsc(enfermero.getId()))
                .extracting(Cita::getId).containsExactly(deOtro.getId());

        assertThat(citaRepository.findByPacienteIdOrderByFechaAsc(paciente.getId()))
                .extracting(Cita::getId)
                .containsExactly(temprano.getId(), deOtro.getId(), tarde.getId(), otroDia.getId());
        assertThat(citaRepository.findByProfesionalIdOrderByFechaAsc(profesional.getId()))
                .extracting(Cita::getId).containsExactly(temprano.getId(), tarde.getId(), otroDia.getId());
        assertThat(citaRepository.findByProfesionalIdAndFechaBetweenOrderByFechaAsc(
                profesional.getId(), BASE, BASE.plusHours(23)))
                .extracting(Cita::getId).containsExactly(temprano.getId(), tarde.getId());
    }

    @Test
    void citaSinFechaViolaIntegridad() {
        assertThatThrownBy(() -> citaRepository.saveAndFlush(new Cita(profesional, paciente, null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void citaSinPacienteOSinProfesionalViolaIntegridad() {
        assertThatThrownBy(() -> citaRepository.saveAndFlush(new Cita(profesional, null, BASE)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> citaRepository.saveAndFlush(new Cita(null, paciente, BASE)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void noSePuedeBorrarUnPacienteConHistorial() {
        citaRepository.saveAndFlush(new Cita(profesional, paciente, BASE));
        clear();
        assertThatThrownBy(() -> {
            pacienteRepository.deleteById(paciente.getId());
            pacienteRepository.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void noSePuedeBorrarUnProfesionalConNominas() {
        nominaRepository.saveAndFlush(new Nomina(new BigDecimal("1500"), profesional));
        clear();
        assertThatThrownBy(() -> {
            profesionalRepository.deleteById(profesional.getId());
            profesionalRepository.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void noSePuedeBorrarUnEnfermeroConNominas() {
        nominaRepository.saveAndFlush(new Nomina(new BigDecimal("1200"), enfermero));
        clear();
        assertThatThrownBy(() -> {
            enfermeroRepository.deleteById(enfermero.getId());
            enfermeroRepository.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void borrarUnMedicoEliminaSusFilasEnAmbasTablas() {
        Medico m = medicoRepository.saveAndFlush(new Medico("Dr. Temporal", null, "TMP-1"));
        clear();
        medicoRepository.deleteById(m.getId());
        medicoRepository.flush();
        assertThat(profesionalRepository.existsById(m.getId())).isFalse();
        Object filas = em.createNativeQuery("select count(*) from medicos where id = :id")
                .setParameter("id", m.getId()).getSingleResult();
        assertThat(((Number) filas).longValue()).isZero();
    }
}
