package com.example.clinica.service;

import com.example.clinica.exception.DuplicateResourceException;
import com.example.clinica.exception.ResourceNotFoundException;
import com.example.clinica.model.Paciente;
import com.example.clinica.model.Rol;
import com.example.clinica.model.Usuario;
import com.example.clinica.repository.PacienteRepository;
import com.example.clinica.repository.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import(PacienteService.class)
class PacienteServiceTest {

    @Autowired private PacienteService service;
    @Autowired private PacienteRepository pacienteRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private EntityManager em;

    private void clear() {
        em.flush();
        em.clear();
    }

    private Usuario usuario(String username, Rol rol) {
        return usuarioRepository.saveAndFlush(new Usuario(username, "$2a$10$hash", rol));
    }

    // ---------- create ----------

    @Test
    void createSinUsuarioRecortaNombreYPersiste() {
        Paciente p = service.create("  Ana López  ", null);
        clear();

        Paciente leido = pacienteRepository.findById(p.getId()).orElseThrow();
        assertThat(leido.getNombre()).isEqualTo("Ana López");
        assertThat(leido.getUsuario()).isNull();
    }

    @Test
    void createConUsuarioPacienteLoVincula() {
        Usuario u = usuario("ana", Rol.PACIENTE);

        Paciente p = service.create("Ana", u.getId());
        clear();

        Paciente leido = pacienteRepository.findById(p.getId()).orElseThrow();
        assertThat(leido.getUsuario().getId()).isEqualTo(u.getId());
        assertThat(pacienteRepository.existsByUsuarioId(u.getId())).isTrue();
    }

    @Test
    void createRechazaNombreNuloOBlanco() {
        assertThatThrownBy(() -> service.create(null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create("   ", null)).isInstanceOf(IllegalArgumentException.class);
        assertThat(pacienteRepository.count()).isZero();
    }

    @Test
    void createConUsuarioInexistenteLanza404() {
        assertThatThrownBy(() -> service.create("Ana", 9999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThat(pacienteRepository.count()).isZero();
    }

    @Test
    void createConUsuarioDeRolNoPacienteSeRechaza() {
        Usuario medico = usuario("medico", Rol.MEDICO);
        Usuario enfermero = usuario("enfermero", Rol.ENFERMERO);

        assertThatThrownBy(() -> service.create("Ana", medico.getId()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create("Ana", enfermero.getId()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(pacienteRepository.count()).isZero();
    }

    @Test
    void createConUsuarioYaVinculadoSeRechaza() {
        Usuario u = usuario("ana", Rol.PACIENTE);
        service.create("Ana", u.getId());
        clear();

        assertThatThrownBy(() -> service.create("Otra", u.getId()))
                .isInstanceOf(DuplicateResourceException.class);
        assertThat(pacienteRepository.count()).isEqualTo(1);
    }

    // ---------- lecturas ----------

    @Test
    void findByIdDevuelvePacienteOLanzaErrores() {
        Paciente p = service.create("Ana", null);
        clear();

        assertThat(service.findById(p.getId()).getNombre()).isEqualTo("Ana");
        assertThatThrownBy(() -> service.findById(9999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.findById(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findAllDevuelveTodos() {
        assertThat(service.findAll()).isEmpty();
        service.create("Ana", null);
        service.create("Luis", null);
        clear();

        assertThat(service.findAll())
                .extracting(Paciente::getNombre)
                .containsExactlyInAnyOrder("Ana", "Luis");
    }

    @Test
    void findByUsuarioIdDevuelvePacienteOLanzaErrores() {
        Usuario u = usuario("ana", Rol.PACIENTE);
        Usuario libre = usuario("libre", Rol.PACIENTE);
        Paciente p = service.create("Ana", u.getId());
        clear();

        assertThat(service.findByUsuarioId(u.getId()).getId()).isEqualTo(p.getId());
        assertThatThrownBy(() -> service.findByUsuarioId(libre.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.findByUsuarioId(9999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.findByUsuarioId(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findByNombreBuscaParcialIgnorandoMayusculas() {
        service.create("Ana López", null);
        service.create("Mariana Pérez", null);
        service.create("Luis Gómez", null);
        clear();

        assertThat(service.findByNombre("  ANA "))
                .extracting(Paciente::getNombre)
                .containsExactlyInAnyOrder("Ana López", "Mariana Pérez");
        assertThat(service.findByNombre("zzz")).isEmpty();
        assertThatThrownBy(() -> service.findByNombre(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findByNombre("  ")).isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- update ----------

    @Test
    void updateManteniendoMismoUsuario() {
        Usuario u = usuario("ana", Rol.PACIENTE);
        Paciente p = service.create("Ana", u.getId());
        clear();

        service.update(p.getId(), "  Ana María ", u.getId());
        clear();

        Paciente leido = pacienteRepository.findById(p.getId()).orElseThrow();
        assertThat(leido.getNombre()).isEqualTo("Ana María");
        assertThat(leido.getUsuario().getId()).isEqualTo(u.getId());
    }

    @Test
    void updateCambiandoDeUsuario() {
        Usuario u1 = usuario("ana", Rol.PACIENTE);
        Usuario u2 = usuario("ana2", Rol.PACIENTE);
        Paciente p = service.create("Ana", u1.getId());
        clear();

        service.update(p.getId(), "Ana", u2.getId());
        clear();

        assertThat(pacienteRepository.findById(p.getId()).orElseThrow().getUsuario().getId())
                .isEqualTo(u2.getId());
        assertThat(pacienteRepository.existsByUsuarioId(u1.getId())).isFalse();
    }

    @Test
    void updateConUsuarioNuloDesvincula() {
        Usuario u = usuario("ana", Rol.PACIENTE);
        Paciente p = service.create("Ana", u.getId());
        clear();

        service.update(p.getId(), "Ana", null);
        clear();

        assertThat(pacienteRepository.findById(p.getId()).orElseThrow().getUsuario()).isNull();
        assertThat(usuarioRepository.existsById(u.getId())).isTrue();
    }

    @Test
    void updateAUsuarioDeOtroPacienteSeRechaza() {
        Usuario u1 = usuario("ana", Rol.PACIENTE);
        Usuario u2 = usuario("luis", Rol.PACIENTE);
        service.create("Ana", u1.getId());
        Paciente luis = service.create("Luis", u2.getId());
        clear();

        assertThatThrownBy(() -> service.update(luis.getId(), "Luis", u1.getId()))
                .isInstanceOf(DuplicateResourceException.class);
        clear();
        assertThat(pacienteRepository.findById(luis.getId()).orElseThrow().getUsuario().getId())
                .isEqualTo(u2.getId());
    }

    @Test
    void updateValidaEntradaYExistencia() {
        Usuario medico = usuario("medico", Rol.MEDICO);
        Usuario enfermero = usuario("enfermero", Rol.ENFERMERO);
        Paciente p = service.create("Ana", null);
        clear();

        assertThatThrownBy(() -> service.update(9999L, "Ana", null))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.update(null, "Ana", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(p.getId(), null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(p.getId(), "   ", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(p.getId(), "Ana", 9999L))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.update(p.getId(), "Ana", medico.getId()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(p.getId(), "Ana", enfermero.getId()))
                .isInstanceOf(IllegalArgumentException.class);
        clear();

        Paciente leido = pacienteRepository.findById(p.getId()).orElseThrow();
        assertThat(leido.getNombre()).isEqualTo("Ana");
        assertThat(leido.getUsuario()).isNull();
    }

    // ---------- delete ----------

    @Test
    void deleteEliminaPacienteSinTocarUsuario() {
        Usuario u = usuario("ana", Rol.PACIENTE);
        Paciente p = service.create("Ana", u.getId());
        clear();

        service.delete(p.getId());
        clear();

        assertThat(pacienteRepository.existsById(p.getId())).isFalse();
        assertThat(usuarioRepository.findById(u.getId()))
                .get()
                .extracting(Usuario::getUsername, Usuario::getRol)
                .containsExactly("ana", Rol.PACIENTE);
    }

    @Test
    void deleteInexistenteLanza404() {
        Paciente p = service.create("Ana", null);
        service.delete(p.getId());
        clear();

        assertThatThrownBy(() -> service.delete(p.getId())).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(9999L)).isInstanceOf(ResourceNotFoundException.class);
    }
}
