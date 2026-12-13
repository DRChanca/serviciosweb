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
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import(ProfesionalService.class)
class ProfesionalServiceTest {

    @Autowired private ProfesionalService service;
    @Autowired private ProfesionalRepository profesionalRepository;
    @Autowired private MedicoRepository medicoRepository;
    @Autowired private EnfermeroRepository enfermeroRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private EntityManager em;
    @MockitoBean private ParkingClient parkingClient;

    private void clear() {
        em.flush();
        em.clear();
    }

    private Usuario usuario(String username, Rol rol) {
        return usuarioRepository.saveAndFlush(new Usuario(username, "$2a$10$hash", rol));
    }

    private long countRows(String table, Long id) {
        return ((Number) em.createNativeQuery("select count(*) from " + table + " where id = :id")
                .setParameter("id", id)
                .getSingleResult()).longValue();
    }

    // ---------- createMedico ----------

    @Test
    void createMedicoSinUsuarioRecortaYPreservaMayusculas() {
        Medico m = service.createMedico("  Dr. Martín Ruiz  ", "  COL-28/abc  ", null);
        clear();

        Medico leido = medicoRepository.findById(m.getId()).orElseThrow();
        assertThat(leido.getNombre()).isEqualTo("Dr. Martín Ruiz");
        assertThat(leido.getNumeroRegistro()).isEqualTo("COL-28/abc");
        assertThat(leido.getUsuario()).isNull();
        assertThat(countRows("profesionales", m.getId())).isEqualTo(1);
        assertThat(countRows("medicos", m.getId())).isEqualTo(1);
        assertThat(countRows("enfermeros", m.getId())).isZero();
    }

    @Test
    void createMedicoConUsuarioMedico() {
        Usuario u = usuario("martin", Rol.MEDICO);

        Medico m = service.createMedico("Dr. Martín", "COL-1", u.getId());
        clear();

        Medico leido = medicoRepository.findById(m.getId()).orElseThrow();
        assertThat(leido.getUsuario().getId()).isEqualTo(u.getId());
    }

    @Test
    void createMedicoRechazaNulosYBlancos() {
        assertThatThrownBy(() -> service.createMedico(null, "COL-1", null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.createMedico("   ", "COL-1", null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.createMedico("Dr. X", null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.createMedico("Dr. X", "  ", null)).isInstanceOf(IllegalArgumentException.class);
        assertThat(profesionalRepository.count()).isZero();
    }

    @Test
    void createMedicoConNumeroRegistroDuplicadoSeRechaza() {
        service.createMedico("Dr. A", "COL-1", null);

        assertThatThrownBy(() -> service.createMedico("Dr. B", "  COL-1 ", null))
                .isInstanceOf(DuplicateResourceException.class);
        assertThat(medicoRepository.count()).isEqualTo(1);
    }

    @Test
    void createMedicoConUsuarioDeRolIncompatibleSeRechaza() {
        Usuario enf = usuario("sara", Rol.ENFERMERO);
        Usuario pac = usuario("laura", Rol.PACIENTE);

        assertThatThrownBy(() -> service.createMedico("Dr. A", "COL-1", enf.getId()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.createMedico("Dr. A", "COL-1", pac.getId()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(profesionalRepository.count()).isZero();
    }

    @Test
    void createMedicoConUsuarioInexistenteLanza404() {
        assertThatThrownBy(() -> service.createMedico("Dr. A", "COL-1", 9999L))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(profesionalRepository.count()).isZero();
    }

    @Test
    void createMedicoConUsuarioYaVinculadoSeRechaza() {
        Usuario u = usuario("martin", Rol.MEDICO);
        service.createMedico("Dr. A", "COL-1", u.getId());
        clear();

        assertThatThrownBy(() -> service.createMedico("Dr. B", "COL-2", u.getId()))
                .isInstanceOf(DuplicateResourceException.class);
        assertThat(profesionalRepository.count()).isEqualTo(1);
    }

    // ---------- createEnfermero ----------

    @Test
    void createEnfermeroSinUsuarioRecorta() {
        Enfermero e = service.createEnfermero("  Enf. Sara Gil  ", null);
        clear();

        Enfermero leido = enfermeroRepository.findById(e.getId()).orElseThrow();
        assertThat(leido.getNombre()).isEqualTo("Enf. Sara Gil");
        assertThat(leido.getUsuario()).isNull();
        assertThat(countRows("profesionales", e.getId())).isEqualTo(1);
        assertThat(countRows("enfermeros", e.getId())).isEqualTo(1);
        assertThat(countRows("medicos", e.getId())).isZero();
    }

    @Test
    void createEnfermeroConUsuarioEnfermero() {
        Usuario u = usuario("sara", Rol.ENFERMERO);

        Enfermero e = service.createEnfermero("Enf. Sara", u.getId());
        clear();

        assertThat(enfermeroRepository.findById(e.getId()).orElseThrow().getUsuario().getId()).isEqualTo(u.getId());
    }

    @Test
    void createEnfermeroRechazaNulosYBlancos() {
        assertThatThrownBy(() -> service.createEnfermero(null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.createEnfermero("  ", null)).isInstanceOf(IllegalArgumentException.class);
        assertThat(profesionalRepository.count()).isZero();
    }

    @Test
    void createEnfermeroConUsuarioDeRolIncompatibleSeRechaza() {
        Usuario med = usuario("martin", Rol.MEDICO);
        Usuario pac = usuario("laura", Rol.PACIENTE);

        assertThatThrownBy(() -> service.createEnfermero("Enf. A", med.getId()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.createEnfermero("Enf. A", pac.getId()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(profesionalRepository.count()).isZero();
    }

    @Test
    void createEnfermeroConUsuarioInexistenteLanza404() {
        assertThatThrownBy(() -> service.createEnfermero("Enf. A", 9999L))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(profesionalRepository.count()).isZero();
    }

    @Test
    void createEnfermeroConUsuarioYaVinculadoSeRechaza() {
        Usuario u = usuario("sara", Rol.ENFERMERO);
        service.createEnfermero("Enf. A", u.getId());
        clear();

        assertThatThrownBy(() -> service.createEnfermero("Enf. B", u.getId()))
                .isInstanceOf(DuplicateResourceException.class);
        assertThat(profesionalRepository.count()).isEqualTo(1);
    }

    // ---------- lecturas ----------

    @Test
    void findByIdDevuelveEntidadDesproxificada() {
        Medico m = service.createMedico("Dr. A", "COL-1", null);
        Enfermero e = service.createEnfermero("Enf. B", null);
        clear();

        Profesional referencia = em.getReference(Profesional.class, m.getId());
        assertThat(referencia).isNotInstanceOf(Medico.class);

        Profesional encontrado = service.findById(m.getId());
        assertThat(encontrado).isExactlyInstanceOf(Medico.class);
        assertThat(((Medico) encontrado).getNumeroRegistro()).isEqualTo("COL-1");

        assertThat(service.findById(e.getId())).isExactlyInstanceOf(Enfermero.class);
    }

    @Test
    void findByIdValidaIdYExistencia() {
        assertThatThrownBy(() -> service.findById(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findById(9999L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findAllYPorTipo() {
        assertThat(service.findAll()).isEmpty();
        assertThat(service.findAllMedicos()).isEmpty();
        assertThat(service.findAllEnfermeros()).isEmpty();

        service.createMedico("Dr. A", "COL-1", null);
        service.createMedico("Dr. B", "COL-2", null);
        service.createEnfermero("Enf. C", null);
        clear();

        assertThat(service.findAll()).extracting(Profesional::getNombre)
                .containsExactlyInAnyOrder("Dr. A", "Dr. B", "Enf. C");
        assertThat(service.findAllMedicos()).extracting(Medico::getNumeroRegistro)
                .containsExactlyInAnyOrder("COL-1", "COL-2");
        assertThat(service.findAllEnfermeros()).extracting(Enfermero::getNombre)
                .containsExactly("Enf. C");
    }

    @Test
    void findByUsuarioIdDevuelveElProfesionalVinculado() {
        Usuario um = usuario("martin", Rol.MEDICO);
        Usuario ue = usuario("sara", Rol.ENFERMERO);
        Usuario libre = usuario("otro", Rol.MEDICO);
        Medico m = service.createMedico("Dr. A", "COL-1", um.getId());
        Enfermero e = service.createEnfermero("Enf. B", ue.getId());
        clear();

        Profesional pm = service.findByUsuarioId(um.getId());
        assertThat(pm).isExactlyInstanceOf(Medico.class);
        assertThat(pm.getId()).isEqualTo(m.getId());

        Profesional pe = service.findByUsuarioId(ue.getId());
        assertThat(pe).isExactlyInstanceOf(Enfermero.class);
        assertThat(pe.getId()).isEqualTo(e.getId());

        assertThatThrownBy(() -> service.findByUsuarioId(libre.getId())).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.findByUsuarioId(9999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.findByUsuarioId(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findByNombreBuscaParcialIgnorandoMayusculas() {
        service.createMedico("Dr. Martín Ruiz", "COL-1", null);
        service.createEnfermero("Enf. Marta Gil", null);
        service.createEnfermero("Enf. Sara López", null);
        clear();

        assertThat(service.findByNombre("  MAR ")).extracting(Profesional::getNombre)
                .containsExactlyInAnyOrder("Dr. Martín Ruiz", "Enf. Marta Gil");
        assertThat(service.findByNombre("zzz")).isEmpty();
        assertThatThrownBy(() -> service.findByNombre(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findByNombre("  ")).isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- updateMedico ----------

    @Test
    void updateMedicoManteniendoNumeroYUsuarioPropios() {
        Usuario u = usuario("martin", Rol.MEDICO);
        Medico m = service.createMedico("Dr. A", "COL-1", u.getId());
        clear();

        service.updateMedico(m.getId(), "  Dr. A Modificado ", " COL-1 ", u.getId());
        clear();

        Medico leido = medicoRepository.findById(m.getId()).orElseThrow();
        assertThat(leido.getNombre()).isEqualTo("Dr. A Modificado");
        assertThat(leido.getNumeroRegistro()).isEqualTo("COL-1");
        assertThat(leido.getUsuario().getId()).isEqualTo(u.getId());
    }

    @Test
    void updateMedicoCambiaNumeroYUsuario() {
        Usuario u1 = usuario("martin", Rol.MEDICO);
        Usuario u2 = usuario("ana", Rol.MEDICO);
        Medico m = service.createMedico("Dr. A", "COL-1", u1.getId());
        clear();

        service.updateMedico(m.getId(), "Dr. A", "COL-99", u2.getId());
        clear();

        Medico leido = medicoRepository.findById(m.getId()).orElseThrow();
        assertThat(leido.getNumeroRegistro()).isEqualTo("COL-99");
        assertThat(leido.getUsuario().getId()).isEqualTo(u2.getId());
        assertThat(medicoRepository.existsByNumeroRegistro("COL-1")).isFalse();
        assertThat(profesionalRepository.existsByUsuarioId(u1.getId())).isFalse();
    }

    @Test
    void updateMedicoDesvinculaUsuario() {
        Usuario u = usuario("martin", Rol.MEDICO);
        Medico m = service.createMedico("Dr. A", "COL-1", u.getId());
        clear();

        service.updateMedico(m.getId(), "Dr. A", "COL-1", null);
        clear();

        assertThat(medicoRepository.findById(m.getId()).orElseThrow().getUsuario()).isNull();
        assertThat(usuarioRepository.existsById(u.getId())).isTrue();
    }

    @Test
    void updateMedicoConNumeroDeOtroSeRechaza() {
        service.createMedico("Dr. A", "COL-1", null);
        Medico b = service.createMedico("Dr. B", "COL-2", null);
        clear();

        assertThatThrownBy(() -> service.updateMedico(b.getId(), "Dr. B", " COL-1 ", null))
                .isInstanceOf(DuplicateResourceException.class);
        clear();
        assertThat(medicoRepository.findById(b.getId()).orElseThrow().getNumeroRegistro()).isEqualTo("COL-2");
    }

    @Test
    void updateMedicoConUsuarioVinculadoAOtroProfesionalSeRechaza() {
        Usuario ua = usuario("martin", Rol.MEDICO);
        Usuario ub = usuario("ana", Rol.MEDICO);
        service.createMedico("Dr. A", "COL-1", ua.getId());
        Medico b = service.createMedico("Dr. B", "COL-2", ub.getId());
        clear();

        assertThatThrownBy(() -> service.updateMedico(b.getId(), "Dr. B", "COL-2", ua.getId()))
                .isInstanceOf(DuplicateResourceException.class);
        clear();
        assertThat(medicoRepository.findById(b.getId()).orElseThrow().getUsuario().getId()).isEqualTo(ub.getId());
    }

    @Test
    void updateMedicoConUsuarioDeRolIncompatibleOInexistenteSeRechaza() {
        Usuario enf = usuario("sara", Rol.ENFERMERO);
        Medico m = service.createMedico("Dr. A", "COL-1", null);
        clear();

        assertThatThrownBy(() -> service.updateMedico(m.getId(), "Dr. A", "COL-1", enf.getId()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateMedico(m.getId(), "Dr. A", "COL-1", 9999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateMedicoValidaEntradaYExistencia() {
        Medico m = service.createMedico("Dr. A", "COL-1", null);
        Enfermero e = service.createEnfermero("Enf. B", null);
        clear();

        assertThatThrownBy(() -> service.updateMedico(null, "Dr. A", "COL-1", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateMedico(9999L, "Dr. A", "COL-1", null))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.updateMedico(e.getId(), "Dr. A", "COL-1", null))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.updateMedico(m.getId(), null, "COL-1", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateMedico(m.getId(), "  ", "COL-1", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateMedico(m.getId(), "Dr. A", null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateMedico(m.getId(), "Dr. A", " ", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- updateEnfermero ----------

    @Test
    void updateEnfermeroManteniendoUsuarioPropio() {
        Usuario u = usuario("sara", Rol.ENFERMERO);
        Enfermero e = service.createEnfermero("Enf. A", u.getId());
        clear();

        service.updateEnfermero(e.getId(), "  Enf. A Modificada ", u.getId());
        clear();

        Enfermero leido = enfermeroRepository.findById(e.getId()).orElseThrow();
        assertThat(leido.getNombre()).isEqualTo("Enf. A Modificada");
        assertThat(leido.getUsuario().getId()).isEqualTo(u.getId());
    }

    @Test
    void updateEnfermeroCambiaYDesvinculaUsuario() {
        Usuario u1 = usuario("sara", Rol.ENFERMERO);
        Usuario u2 = usuario("pablo", Rol.ENFERMERO);
        Enfermero e = service.createEnfermero("Enf. A", u1.getId());
        clear();

        service.updateEnfermero(e.getId(), "Enf. A", u2.getId());
        clear();
        assertThat(enfermeroRepository.findById(e.getId()).orElseThrow().getUsuario().getId()).isEqualTo(u2.getId());

        service.updateEnfermero(e.getId(), "Enf. A", null);
        clear();
        assertThat(enfermeroRepository.findById(e.getId()).orElseThrow().getUsuario()).isNull();
        assertThat(usuarioRepository.existsById(u2.getId())).isTrue();
    }

    @Test
    void updateEnfermeroConUsuarioVinculadoAOtroProfesionalSeRechaza() {
        Usuario ua = usuario("sara", Rol.ENFERMERO);
        service.createEnfermero("Enf. A", ua.getId());
        Enfermero b = service.createEnfermero("Enf. B", null);
        clear();

        assertThatThrownBy(() -> service.updateEnfermero(b.getId(), "Enf. B", ua.getId()))
                .isInstanceOf(DuplicateResourceException.class);
        clear();
        assertThat(enfermeroRepository.findById(b.getId()).orElseThrow().getUsuario()).isNull();
    }

    @Test
    void updateEnfermeroConUsuarioDeRolIncompatibleOInexistenteSeRechaza() {
        Usuario med = usuario("martin", Rol.MEDICO);
        Enfermero e = service.createEnfermero("Enf. A", null);
        clear();

        assertThatThrownBy(() -> service.updateEnfermero(e.getId(), "Enf. A", med.getId()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateEnfermero(e.getId(), "Enf. A", 9999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateEnfermeroValidaEntradaYExistencia() {
        Enfermero e = service.createEnfermero("Enf. A", null);
        Medico m = service.createMedico("Dr. B", "COL-1", null);
        clear();

        assertThatThrownBy(() -> service.updateEnfermero(null, "Enf. A", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateEnfermero(9999L, "Enf. A", null))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.updateEnfermero(m.getId(), "Enf. A", null))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.updateEnfermero(e.getId(), null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateEnfermero(e.getId(), "  ", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- update polimórfico ----------

    @Test
    void updatePolimorficoSobreMedico() {
        Usuario u = usuario("martin", Rol.MEDICO);
        Medico m = service.createMedico("Dr. A", "COL-1", null);
        clear();

        Profesional actualizado = service.update(m.getId(), " Dr. Nuevo ", " COL-2 ", u.getId());
        assertThat(actualizado).isExactlyInstanceOf(Medico.class);
        clear();

        Medico leido = medicoRepository.findById(m.getId()).orElseThrow();
        assertThat(leido.getNombre()).isEqualTo("Dr. Nuevo");
        assertThat(leido.getNumeroRegistro()).isEqualTo("COL-2");
        assertThat(leido.getUsuario().getId()).isEqualTo(u.getId());
    }

    @Test
    void updatePolimorficoSobreMedicoAplicaLasMismasValidaciones() {
        service.createMedico("Dr. A", "COL-1", null);
        Medico b = service.createMedico("Dr. B", "COL-2", null);
        Usuario enf = usuario("sara", Rol.ENFERMERO);
        clear();

        assertThatThrownBy(() -> service.update(b.getId(), "Dr. B", "COL-1", null))
                .isInstanceOf(DuplicateResourceException.class);
        assertThatThrownBy(() -> service.update(b.getId(), "Dr. B", null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(b.getId(), "Dr. B", "COL-2", enf.getId()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void updatePolimorficoSobreEnfermero() {
        Usuario u = usuario("sara", Rol.ENFERMERO);
        Enfermero e = service.createEnfermero("Enf. A", null);
        clear();

        Profesional actualizado = service.update(e.getId(), " Enf. Nueva ", null, u.getId());
        assertThat(actualizado).isExactlyInstanceOf(Enfermero.class);
        clear();
        Enfermero leido = enfermeroRepository.findById(e.getId()).orElseThrow();
        assertThat(leido.getNombre()).isEqualTo("Enf. Nueva");
        assertThat(leido.getUsuario().getId()).isEqualTo(u.getId());

        service.update(e.getId(), "Enf. Nueva", "   ", null);
        clear();
        assertThat(enfermeroRepository.findById(e.getId()).orElseThrow().getUsuario()).isNull();
    }

    @Test
    void updatePolimorficoRechazaNumeroRegistroEnEnfermero() {
        Enfermero e = service.createEnfermero("Enf. A", null);
        clear();

        assertThatThrownBy(() -> service.update(e.getId(), "Enf. A", "COL-1", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Un enfermero no puede tener número de registro");
        clear();
        assertThat(medicoRepository.count()).isZero();
        assertThat(enfermeroRepository.existsById(e.getId())).isTrue();
    }

    @Test
    void updatePolimorficoValidaIdYExistencia() {
        assertThatThrownBy(() -> service.update(null, "X", null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(9999L, "X", null, null)).isInstanceOf(ResourceNotFoundException.class);
    }

    // ---------- delete ----------

    @Test
    void deleteMedicoBorraTablasHerenciaYConservaUsuario() {
        Usuario u = usuario("martin", Rol.MEDICO);
        Medico m = service.createMedico("Dr. A", "COL-1", u.getId());
        clear();

        service.delete(m.getId());
        clear();

        assertThat(countRows("profesionales", m.getId())).isZero();
        assertThat(countRows("medicos", m.getId())).isZero();
        assertThat(profesionalRepository.existsById(m.getId())).isFalse();
        assertThat(usuarioRepository.existsById(u.getId())).isTrue();
    }

    @Test
    void deleteEnfermeroBorraTablasHerenciaYConservaUsuario() {
        Usuario u = usuario("sara", Rol.ENFERMERO);
        Enfermero e = service.createEnfermero("Enf. A", u.getId());
        clear();

        service.delete(e.getId());
        clear();

        assertThat(countRows("profesionales", e.getId())).isZero();
        assertThat(countRows("enfermeros", e.getId())).isZero();
        assertThat(usuarioRepository.existsById(u.getId())).isTrue();
    }

    @Test
    void deleteInexistenteONuloSeRechaza() {
        Medico m = service.createMedico("Dr. A", "COL-1", null);
        service.delete(m.getId());
        clear();

        assertThatThrownBy(() -> service.delete(m.getId())).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(9999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(null)).isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- coches: anadirCoche ----------

    @Test
    void anadirCocheMedicoSinCochesNormalizaYRegistra() {
        Medico m = service.createMedico("Dr. A", "COL-1", null);
        clear();
        MatriculaParkingResponse esperado = new MatriculaParkingResponse(10L, "1234ABC", m.getId());
        when(parkingClient.contarMatriculasPorProfesional(m.getId())).thenReturn(0L);
        when(parkingClient.registrarMatricula(m.getId(), "1234ABC")).thenReturn(esperado);

        assertThat(service.anadirCoche(m.getId(), "  1234abc ")).isEqualTo(esperado);
        verify(parkingClient).registrarMatricula(m.getId(), "1234ABC");
    }

    @Test
    void anadirCocheMedicoConUnCochePermitido() {
        Medico m = service.createMedico("Dr. A", "COL-1", null);
        clear();
        MatriculaParkingResponse esperado = new MatriculaParkingResponse(11L, "5678DEF", m.getId());
        when(parkingClient.contarMatriculasPorProfesional(m.getId())).thenReturn(1L);
        when(parkingClient.registrarMatricula(m.getId(), "5678DEF")).thenReturn(esperado);

        assertThat(service.anadirCoche(m.getId(), "5678def")).isEqualTo(esperado);
    }

    @Test
    void anadirCocheMedicoConDosCochesSuperaLimite() {
        Medico m = service.createMedico("Dr. A", "COL-1", null);
        clear();
        when(parkingClient.contarMatriculasPorProfesional(m.getId())).thenReturn(2L);

        assertThatThrownBy(() -> service.anadirCoche(m.getId(), "9999ZZZ"))
                .isInstanceOf(LimiteCochesExcedidoException.class)
                .hasMessageContaining("2");
        verify(parkingClient, never()).registrarMatricula(anyLong(), anyString());
    }

    @Test
    void anadirCocheEnfermeroSinCochesPermitido() {
        Enfermero e = service.createEnfermero("Enf. A", null);
        clear();
        MatriculaParkingResponse esperado = new MatriculaParkingResponse(12L, "1111AAA", e.getId());
        when(parkingClient.contarMatriculasPorProfesional(e.getId())).thenReturn(0L);
        when(parkingClient.registrarMatricula(e.getId(), "1111AAA")).thenReturn(esperado);

        assertThat(service.anadirCoche(e.getId(), "1111aaa")).isEqualTo(esperado);
    }

    @Test
    void anadirCocheEnfermeroConUnCocheSuperaLimite() {
        Enfermero e = service.createEnfermero("Enf. A", null);
        clear();
        when(parkingClient.contarMatriculasPorProfesional(e.getId())).thenReturn(1L);

        assertThatThrownBy(() -> service.anadirCoche(e.getId(), "2222BBB"))
                .isInstanceOf(LimiteCochesExcedidoException.class)
                .hasMessageContaining("1");
        verify(parkingClient, never()).registrarMatricula(anyLong(), anyString());
    }

    @Test
    void anadirCocheMatriculaNulaOBlancaSeRechazaSinLlamarAParking() {
        Medico m = service.createMedico("Dr. A", "COL-1", null);
        clear();

        assertThatThrownBy(() -> service.anadirCoche(m.getId(), null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.anadirCoche(m.getId(), "   ")).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(parkingClient);
    }

    @Test
    void anadirCocheProfesionalNuloOInexistenteSinLlamarAParking() {
        assertThatThrownBy(() -> service.anadirCoche(null, "1234ABC")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.anadirCoche(9999L, "1234ABC")).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(parkingClient);
    }

    @Test
    void anadirCochePropagaDuplicadoDeParking() {
        Medico m = service.createMedico("Dr. A", "COL-1", null);
        clear();
        when(parkingClient.contarMatriculasPorProfesional(m.getId())).thenReturn(0L);
        when(parkingClient.registrarMatricula(m.getId(), "1234ABC"))
                .thenThrow(new DuplicateResourceException("Ya existe la matrícula 1234ABC"));

        assertThatThrownBy(() -> service.anadirCoche(m.getId(), "1234abc"))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("Ya existe la matrícula 1234ABC");
    }

    // ---------- coches: eliminarCoche ----------

    @Test
    void eliminarCocheEncuentraIgnorandoMayusculasYEspacios() {
        Medico m = service.createMedico("Dr. A", "COL-1", null);
        clear();
        when(parkingClient.obtenerMatriculasPorProfesional(m.getId())).thenReturn(List.of(
                new MatriculaParkingResponse(1L, "AAA111", m.getId()),
                new MatriculaParkingResponse(2L, " bbb222 ", m.getId())));

        service.eliminarCoche(m.getId(), "  Bbb222");

        verify(parkingClient).eliminarMatricula(2L);
    }

    @Test
    void eliminarCocheMatriculaNoDelProfesionalLanzaNotFound() {
        Medico m = service.createMedico("Dr. A", "COL-1", null);
        clear();
        when(parkingClient.obtenerMatriculasPorProfesional(m.getId())).thenReturn(List.of(
                new MatriculaParkingResponse(1L, "AAA111", m.getId())));

        assertThatThrownBy(() -> service.eliminarCoche(m.getId(), "ZZZ999"))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(parkingClient, never()).eliminarMatricula(any());
    }

    @Test
    void eliminarCocheSinCochesLanzaNotFound() {
        Enfermero e = service.createEnfermero("Enf. A", null);
        clear();
        when(parkingClient.obtenerMatriculasPorProfesional(e.getId())).thenReturn(List.of());

        assertThatThrownBy(() -> service.eliminarCoche(e.getId(), "AAA111"))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(parkingClient, never()).eliminarMatricula(any());
    }

    @Test
    void eliminarCocheProfesionalNuloOInexistenteOMatriculaInvalidaSeRechaza() {
        Medico m = service.createMedico("Dr. A", "COL-1", null);
        clear();

        assertThatThrownBy(() -> service.eliminarCoche(null, "AAA111")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.eliminarCoche(9999L, "AAA111")).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.eliminarCoche(m.getId(), null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.eliminarCoche(m.getId(), " ")).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(parkingClient);
    }

    // ---------- coches: consultas ----------

    @Test
    void obtenerCochesDevuelveListaDeParking() {
        Medico m = service.createMedico("Dr. A", "COL-1", null);
        clear();
        List<MatriculaParkingResponse> coches = List.of(new MatriculaParkingResponse(1L, "AAA111", m.getId()));
        when(parkingClient.obtenerMatriculasPorProfesional(m.getId())).thenReturn(coches);

        assertThat(service.obtenerCoches(m.getId())).isEqualTo(coches);
    }

    @Test
    void obtenerHistorialDevuelveListaDeParking() {
        Enfermero e = service.createEnfermero("Enf. A", null);
        clear();
        List<EstanciaParkingResponse> historial = List.of(new EstanciaParkingResponse(
                1L, "AAA111", LocalDateTime.of(2026, 12, 1, 8, 0), LocalDateTime.of(2026, 12, 1, 16, 0)));
        when(parkingClient.obtenerHistorialPorProfesional(e.getId())).thenReturn(historial);

        assertThat(service.obtenerHistorial(e.getId())).isEqualTo(historial);
    }

    @Test
    void obtenerCochesDentroDevuelveListaDeParking() {
        Medico m = service.createMedico("Dr. A", "COL-1", null);
        clear();
        List<EstanciaParkingResponse> dentro = List.of(new EstanciaParkingResponse(
                2L, "BBB222", LocalDateTime.of(2026, 12, 13, 7, 30), null));
        when(parkingClient.obtenerCochesDentroPorProfesional(m.getId())).thenReturn(dentro);

        assertThat(service.obtenerCochesDentro(m.getId())).isEqualTo(dentro);
    }

    @Test
    void consultasDeCochesRechazanProfesionalNuloOInexistenteSinLlamarAParking() {
        assertThatThrownBy(() -> service.obtenerCoches(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.obtenerCoches(9999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.obtenerHistorial(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.obtenerHistorial(9999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.obtenerCochesDentro(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.obtenerCochesDentro(9999L)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(parkingClient);
    }
}
