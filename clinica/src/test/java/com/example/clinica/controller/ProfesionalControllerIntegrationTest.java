package com.example.clinica.controller;

import com.example.clinica.client.ParkingClient;
import com.example.clinica.dto.parking.EstanciaParkingResponse;
import com.example.clinica.dto.parking.MatriculaParkingResponse;
import com.example.clinica.exception.DuplicateResourceException;
import com.example.clinica.exception.ParkingServiceException;
import com.example.clinica.model.Enfermero;
import com.example.clinica.model.Medico;
import com.example.clinica.model.Paciente;
import com.example.clinica.model.Rol;
import com.example.clinica.model.Usuario;
import com.example.clinica.repository.CitaRepository;
import com.example.clinica.repository.EnfermeroRepository;
import com.example.clinica.repository.MedicoRepository;
import com.example.clinica.repository.NominaRepository;
import com.example.clinica.repository.PacienteRepository;
import com.example.clinica.repository.ProfesionalRepository;
import com.example.clinica.repository.TratamientoRepository;
import com.example.clinica.repository.UsuarioRepository;
import com.example.clinica.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ProfesionalControllerIntegrationTest {

    private static final String BASE = "/clinica/profesional";
    private static final String PASSWORD = "Password123!";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private PacienteRepository pacienteRepository;
    @Autowired private ProfesionalRepository profesionalRepository;
    @Autowired private MedicoRepository medicoRepository;
    @Autowired private EnfermeroRepository enfermeroRepository;
    @Autowired private NominaRepository nominaRepository;
    @Autowired private TratamientoRepository tratamientoRepository;
    @Autowired private CitaRepository citaRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    @MockitoBean private ParkingClient parkingClient;

    @BeforeEach
    void cleanDb() {
        citaRepository.deleteAllInBatch();
        tratamientoRepository.deleteAllInBatch();
        nominaRepository.deleteAllInBatch();
        pacienteRepository.deleteAllInBatch();
        medicoRepository.deleteAllInBatch();
        enfermeroRepository.deleteAllInBatch();
        profesionalRepository.deleteAllInBatch();
        usuarioRepository.deleteAllInBatch();
    }

    // ---------- helpers ----------

    private Usuario persistUser(String username, Rol rol) {
        return usuarioRepository.save(new Usuario(username, passwordEncoder.encode(PASSWORD), rol));
    }

    private String token(Usuario usuario) {
        return "Bearer " + jwtService.generateToken(usuario);
    }

    private String pacienteToken() {
        Usuario u = persistUser("paciente", Rol.PACIENTE);
        pacienteRepository.save(new Paciente("Paciente Uno", u));
        return token(u);
    }

    /** Sanitario sin perfil profesional (para los tests que no necesitan /coche). */
    private String medicoToken() {
        return token(persistUser("medico-auth", Rol.MEDICO));
    }

    private String enfermeroToken() {
        return token(persistUser("enfermero-auth", Rol.ENFERMERO));
    }

    private Medico persistMedico(String username, String nombre, String numeroRegistro) {
        Usuario u = username == null ? null : persistUser(username, Rol.MEDICO);
        return medicoRepository.save(new Medico(nombre, u, numeroRegistro));
    }

    private Enfermero persistEnfermero(String username, String nombre) {
        Usuario u = username == null ? null : persistUser(username, Rol.ENFERMERO);
        return enfermeroRepository.save(new Enfermero(nombre, u));
    }

    private String tokenOf(String username) {
        return token(usuarioRepository.findByUsernameIgnoreCase(username).orElseThrow());
    }

    private ResultActions perform(MockHttpServletRequestBuilder builder, String bearer, Object body) throws Exception {
        if (bearer != null) {
            builder.header("Authorization", bearer);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(builder);
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static Map<String, Object> medicoBody(String nombre, String numeroRegistro, Long usuarioId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("nombre", nombre);
        body.put("numeroRegistro", numeroRegistro);
        body.put("usuarioId", usuarioId);
        return body;
    }

    private static Map<String, Object> enfermeroBody(String nombre, Long usuarioId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("nombre", nombre);
        body.put("usuarioId", usuarioId);
        return body;
    }

    private static Map<String, Object> cocheBody(String matricula) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("matricula", matricula);
        return body;
    }

    // ---------- 401 sin token ----------

    @Test
    void todosLosEndpointsSinTokenDevuelven401() throws Exception {
        List<MockHttpServletRequestBuilder> requests = List.of(
                post(BASE + "/medico"), post(BASE + "/enfermero"),
                get(BASE), get(BASE + "/medico"), get(BASE + "/enfermero"),
                get(BASE + "/buscar").param("nombre", "x"), get(BASE + "/1"),
                put(BASE + "/1"), delete(BASE + "/1"),
                post(BASE + "/coche"), get(BASE + "/coche"), delete(BASE + "/coche/1234ABC"),
                get(BASE + "/coche/dentro"), get(BASE + "/coche/historial"));
        for (MockHttpServletRequestBuilder request : requests) {
            perform(request, null, Map.of())
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401));
        }
        verifyNoInteractions(parkingClient);
    }

    // ---------- PACIENTE ----------

    @Test
    void pacientePuedeLeerProfesionales() throws Exception {
        Medico medico = persistMedico(null, "Dr. House", "COL-1");
        persistEnfermero(null, "Enf. Joy");
        String bearer = pacienteToken();

        perform(get(BASE), bearer, null).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        perform(get(BASE + "/medico"), bearer, null).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].tipo").value("MEDICO"));
        perform(get(BASE + "/enfermero"), bearer, null).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].tipo").value("ENFERMERO"));
        perform(get(BASE + "/buscar").param("nombre", "house"), bearer, null).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].nombre").value("Dr. House"));
        perform(get(BASE + "/" + medico.getId()), bearer, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(medico.getId()))
                .andExpect(jsonPath("$.numeroRegistro").value("COL-1"))
                .andExpect(jsonPath("$.maxCoches").value(2));
    }

    @Test
    void pacienteNoPuedeEscribirProfesionalesNiGestionarCoches() throws Exception {
        Medico medico = persistMedico(null, "Dr. House", "COL-1");
        String bearer = pacienteToken();

        perform(post(BASE + "/medico"), bearer, medicoBody("Dr. Nuevo", "COL-2", null)).andExpect(status().isForbidden());
        perform(post(BASE + "/enfermero"), bearer, enfermeroBody("Enf. Nueva", null)).andExpect(status().isForbidden());
        perform(put(BASE + "/" + medico.getId()), bearer, medicoBody("Otro", "COL-9", null))
                .andExpect(status().isForbidden());
        perform(delete(BASE + "/" + medico.getId()), bearer, null).andExpect(status().isForbidden());

        perform(post(BASE + "/coche"), bearer, cocheBody("1234ABC")).andExpect(status().isForbidden());
        perform(get(BASE + "/coche"), bearer, null).andExpect(status().isForbidden());
        perform(delete(BASE + "/coche/1234ABC"), bearer, null).andExpect(status().isForbidden());
        perform(get(BASE + "/coche/dentro"), bearer, null).andExpect(status().isForbidden());
        perform(get(BASE + "/coche/historial"), bearer, null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        assertThat(profesionalRepository.count()).isEqualTo(1);
        assertThat(medicoRepository.findById(medico.getId()).orElseThrow().getNombre()).isEqualTo("Dr. House");
        verifyNoInteractions(parkingClient);
    }

    // ---------- create ----------

    @Test
    void medicoYEnfermeroCreanMedicos() throws Exception {
        for (String[] caso : new String[][] {{medicoToken(), "COL-A"}, {enfermeroToken(), "COL-B"}}) {
            perform(post(BASE + "/medico"), caso[0], medicoBody("  Dr. " + caso[1] + "  ", "  " + caso[1] + " ", null))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").isNumber())
                    .andExpect(jsonPath("$.tipo").value("MEDICO"))
                    .andExpect(jsonPath("$.nombre").value("Dr. " + caso[1]))
                    .andExpect(jsonPath("$.numeroRegistro").value(caso[1]))
                    .andExpect(jsonPath("$.maxCoches").value(2))
                    .andExpect(jsonPath("$.usuarioId").doesNotExist());
        }
        assertThat(medicoRepository.count()).isEqualTo(2);
    }

    @Test
    void crearMedicoVinculadoAUsuario() throws Exception {
        Usuario u = persistUser("drlink", Rol.MEDICO);
        perform(post(BASE + "/medico"), enfermeroToken(), medicoBody("Dr. Link", "COL-L", u.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usuarioId").value(u.getId()));
        assertThat(medicoRepository.findByUsuarioId(u.getId())).isPresent();
    }

    @Test
    void medicoYEnfermeroCreanEnfermeros() throws Exception {
        Usuario u = persistUser("enflink", Rol.ENFERMERO);
        perform(post(BASE + "/enfermero"), medicoToken(), enfermeroBody(" Enf. Ana ", u.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("ENFERMERO"))
                .andExpect(jsonPath("$.nombre").value("Enf. Ana"))
                .andExpect(jsonPath("$.numeroRegistro").doesNotExist())
                .andExpect(jsonPath("$.maxCoches").value(1))
                .andExpect(jsonPath("$.usuarioId").value(u.getId()));
        perform(post(BASE + "/enfermero"), enfermeroToken(), enfermeroBody("Enf. Luis", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.maxCoches").value(1));
        assertThat(enfermeroRepository.count()).isEqualTo(2);
    }

    @Test
    void crearConDatosInvalidosDevuelve400() throws Exception {
        String bearer = medicoToken();
        MvcResult r = perform(post(BASE + "/medico"), bearer, medicoBody(" ", "x".repeat(101), null))
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(json(r).get("fieldErrors").has("nombre")).isTrue();
        assertThat(json(r).get("fieldErrors").has("numeroRegistro")).isTrue();

        r = perform(post(BASE + "/medico"), bearer, medicoBody("Dr. Sin", null, null))
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(json(r).get("fieldErrors").has("numeroRegistro")).isTrue();

        r = perform(post(BASE + "/enfermero"), bearer, enfermeroBody("x".repeat(151), null))
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(json(r).get("fieldErrors").has("nombre")).isTrue();

        perform(post(BASE + "/medico").contentType(MediaType.APPLICATION_JSON).content("{malformado"), bearer, null)
                .andExpect(status().isBadRequest());
        assertThat(profesionalRepository.count()).isZero();
    }

    @Test
    void crearConUsuarioDeRolIncorrectoDevuelve400() throws Exception {
        Usuario enf = persistUser("enf", Rol.ENFERMERO);
        Usuario med = persistUser("med", Rol.MEDICO);
        String bearer = medicoToken();
        perform(post(BASE + "/medico"), bearer, medicoBody("Dr. X", "COL-X", enf.getId()))
                .andExpect(status().isBadRequest());
        perform(post(BASE + "/enfermero"), bearer, enfermeroBody("Enf. X", med.getId()))
                .andExpect(status().isBadRequest());
        assertThat(profesionalRepository.count()).isZero();
    }

    @Test
    void crearConUsuarioInexistenteDevuelve404() throws Exception {
        String bearer = medicoToken();
        perform(post(BASE + "/medico"), bearer, medicoBody("Dr. X", "COL-X", 999_999L))
                .andExpect(status().isNotFound());
        perform(post(BASE + "/enfermero"), bearer, enfermeroBody("Enf. X", 999_999L))
                .andExpect(status().isNotFound());
        assertThat(profesionalRepository.count()).isZero();
    }

    @Test
    void crearConflictosDevuelven409() throws Exception {
        persistMedico("drdup", "Dr. Dup", "COL-DUP");
        persistEnfermero("enfdup", "Enf. Dup");
        String bearer = medicoToken();

        perform(post(BASE + "/medico"), bearer, medicoBody("Dr. Otro", " COL-DUP ", null))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));
        Long drdupId = usuarioRepository.findByUsernameIgnoreCase("drdup").orElseThrow().getId();
        perform(post(BASE + "/medico"), bearer, medicoBody("Dr. Otro", "COL-NEW", drdupId))
                .andExpect(status().isConflict());
        Long enfdupId = usuarioRepository.findByUsernameIgnoreCase("enfdup").orElseThrow().getId();
        perform(post(BASE + "/enfermero"), bearer, enfermeroBody("Enf. Otra", enfdupId))
                .andExpect(status().isConflict());
        assertThat(profesionalRepository.count()).isEqualTo(2);
    }

    // ---------- lecturas ----------

    @Test
    void listadosYBusquedaDevuelvenTipoYMaxCoches() throws Exception {
        Medico m = persistMedico("drlist", "Laura Médica", "COL-L1");
        persistEnfermero(null, "Lorenzo Enfermero");
        persistEnfermero(null, "Pedro");
        String bearer = enfermeroToken();

        perform(get(BASE), bearer, null).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].tipo", containsInAnyOrder("MEDICO", "ENFERMERO", "ENFERMERO")))
                .andExpect(jsonPath("$[*].maxCoches", containsInAnyOrder(2, 1, 1)));
        perform(get(BASE + "/medico"), bearer, null).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].usuarioId").value(m.getUsuario().getId()));
        perform(get(BASE + "/enfermero"), bearer, null).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        perform(get(BASE + "/buscar").param("nombre", "LO"), bearer, null).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nombre").value("Lorenzo Enfermero"));
        perform(get(BASE + "/buscar").param("nombre", "la"), bearer, null).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].tipo").value("MEDICO"));
    }

    @Test
    void buscarSinNombreOVacioDevuelve400() throws Exception {
        String bearer = medicoToken();
        perform(get(BASE + "/buscar"), bearer, null).andExpect(status().isBadRequest());
        perform(get(BASE + "/buscar").param("nombre", "  "), bearer, null).andExpect(status().isBadRequest());
    }

    @Test
    void findByIdInexistenteDevuelve404YNoNumericoDevuelve400() throws Exception {
        String bearer = medicoToken();
        perform(get(BASE + "/999999"), bearer, null).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        perform(get(BASE + "/abc"), bearer, null).andExpect(status().isBadRequest());
    }

    @Test
    void findByIdDeEnfermeroDevuelveTipoEnfermero() throws Exception {
        Enfermero e = persistEnfermero("enfid", "Enf. Id");
        perform(get(BASE + "/" + e.getId()), medicoToken(), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("ENFERMERO"))
                .andExpect(jsonPath("$.numeroRegistro").doesNotExist())
                .andExpect(jsonPath("$.maxCoches").value(1))
                .andExpect(jsonPath("$.usuarioId").value(e.getUsuario().getId()));
    }

    // ---------- update ----------

    @Test
    void actualizarMedicoYEnfermero() throws Exception {
        Medico m = persistMedico(null, "Dr. Viejo", "COL-V");
        Enfermero e = persistEnfermero(null, "Enf. Vieja");
        Usuario uEnf = persistUser("enfnuevo", Rol.ENFERMERO);

        perform(put(BASE + "/" + m.getId()), medicoToken(), medicoBody(" Dr. Nuevo ", " COL-N ", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Dr. Nuevo"))
                .andExpect(jsonPath("$.numeroRegistro").value("COL-N"))
                .andExpect(jsonPath("$.maxCoches").value(2));
        perform(put(BASE + "/" + e.getId()), enfermeroToken(), medicoBody("Enf. Nueva", null, uEnf.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("ENFERMERO"))
                .andExpect(jsonPath("$.nombre").value("Enf. Nueva"))
                .andExpect(jsonPath("$.usuarioId").value(uEnf.getId()));

        assertThat(medicoRepository.findById(m.getId()).orElseThrow().getNumeroRegistro()).isEqualTo("COL-N");
        assertThat(enfermeroRepository.findByUsuarioId(uEnf.getId())).isPresent();
    }

    @Test
    void actualizarEnfermeroConNumeroRegistroDevuelve400() throws Exception {
        Enfermero e = persistEnfermero(null, "Enf. X");
        MvcResult r = perform(put(BASE + "/" + e.getId()), medicoToken(), medicoBody("Enf. X", "COL-1", null))
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(json(r).get("message").asString()).isEqualTo("Un enfermero no puede tener número de registro");
    }

    @Test
    void actualizarMedicoSinNumeroRegistroODatosInvalidosDevuelve400() throws Exception {
        Medico m = persistMedico(null, "Dr. X", "COL-X");
        String bearer = medicoToken();
        perform(put(BASE + "/" + m.getId()), bearer, medicoBody("Dr. X", null, null))
                .andExpect(status().isBadRequest());
        MvcResult r = perform(put(BASE + "/" + m.getId()), bearer, medicoBody("", "x".repeat(101), null))
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(json(r).get("fieldErrors").has("nombre")).isTrue();
        assertThat(json(r).get("fieldErrors").has("numeroRegistro")).isTrue();
        assertThat(medicoRepository.findById(m.getId()).orElseThrow().getNombre()).isEqualTo("Dr. X");
    }

    @Test
    void actualizarInexistenteDevuelve404() throws Exception {
        perform(put(BASE + "/999999"), medicoToken(), medicoBody("Dr. X", "COL-X", null))
                .andExpect(status().isNotFound());
    }

    @Test
    void actualizarConNumeroRegistroDuplicadoDevuelve409() throws Exception {
        persistMedico(null, "Dr. A", "COL-A");
        Medico b = persistMedico(null, "Dr. B", "COL-B");
        perform(put(BASE + "/" + b.getId()), enfermeroToken(), medicoBody("Dr. B", "COL-A", null))
                .andExpect(status().isConflict());
        assertThat(medicoRepository.findById(b.getId()).orElseThrow().getNumeroRegistro()).isEqualTo("COL-B");
    }

    // ---------- delete ----------

    @Test
    void medicoYEnfermeroBorranProfesionales() throws Exception {
        Medico m = persistMedico(null, "Dr. Borrar", "COL-D");
        Enfermero e = persistEnfermero(null, "Enf. Borrar");
        perform(delete(BASE + "/" + m.getId()), enfermeroToken(), null).andExpect(status().isNoContent());
        perform(delete(BASE + "/" + e.getId()), medicoToken(), null).andExpect(status().isNoContent());
        assertThat(profesionalRepository.count()).isZero();
        perform(delete(BASE + "/" + m.getId()), tokenOf("medico-auth"), null).andExpect(status().isNotFound());
    }

    // ---------- coches ----------

    @Test
    void medicoConUnCochePuedeAnadirElSegundo() throws Exception {
        Medico m = persistMedico("drcoche", "Dr. Coche", "COL-C");
        when(parkingClient.contarMatriculasPorProfesional(m.getId())).thenReturn(1L);
        when(parkingClient.registrarMatricula(m.getId(), "1234ABC"))
                .thenReturn(new MatriculaParkingResponse(10L, "1234ABC", m.getId()));

        perform(post(BASE + "/coche"), tokenOf("drcoche"), cocheBody(" 1234abc "))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.matricula").value("1234ABC"))
                .andExpect(jsonPath("$.profesionalId").value(m.getId()));
        verify(parkingClient).registrarMatricula(m.getId(), "1234ABC");
    }

    @Test
    void medicoConDosCochesRecibe409() throws Exception {
        Medico m = persistMedico("drlleno", "Dr. Lleno", "COL-LL");
        when(parkingClient.contarMatriculasPorProfesional(m.getId())).thenReturn(2L);

        perform(post(BASE + "/coche"), tokenOf("drlleno"), cocheBody("9999ZZZ"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
        verify(parkingClient, never()).registrarMatricula(anyLong(), anyString());
    }

    @Test
    void enfermeroSinCochesPuedeAnadirElPrimero() throws Exception {
        Enfermero e = persistEnfermero("enfcoche", "Enf. Coche");
        when(parkingClient.contarMatriculasPorProfesional(e.getId())).thenReturn(0L);
        when(parkingClient.registrarMatricula(e.getId(), "1111AAA"))
                .thenReturn(new MatriculaParkingResponse(20L, "1111AAA", e.getId()));

        perform(post(BASE + "/coche"), tokenOf("enfcoche"), cocheBody("1111AAA"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.profesionalId").value(e.getId()));
        verify(parkingClient).registrarMatricula(e.getId(), "1111AAA");
    }

    @Test
    void enfermeroConUnCocheRecibe409() throws Exception {
        Enfermero e = persistEnfermero("enflleno", "Enf. Llena");
        when(parkingClient.contarMatriculasPorProfesional(e.getId())).thenReturn(1L);

        perform(post(BASE + "/coche"), tokenOf("enflleno"), cocheBody("2222BBB"))
                .andExpect(status().isConflict());
        verify(parkingClient, never()).registrarMatricula(anyLong(), anyString());
    }

    @Test
    void anadirCocheConFalloDeParkingDevuelve502() throws Exception {
        Medico m = persistMedico("drfallo", "Dr. Fallo", "COL-F");
        when(parkingClient.contarMatriculasPorProfesional(m.getId()))
                .thenThrow(new ParkingServiceException("Servicio de parking no disponible"));

        perform(post(BASE + "/coche"), tokenOf("drfallo"), cocheBody("3333CCC"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502))
                .andExpect(jsonPath("$.message").value("Servicio de parking no disponible"));
    }

    @Test
    void anadirCocheConMatriculaDuplicadaDevuelve409() throws Exception {
        Medico m = persistMedico("drdupcoche", "Dr. Dup", "COL-DC");
        when(parkingClient.contarMatriculasPorProfesional(m.getId())).thenReturn(0L);
        when(parkingClient.registrarMatricula(m.getId(), "4444DDD"))
                .thenThrow(new DuplicateResourceException(
                        "La matrícula 4444DDD ya está registrada"));

        perform(post(BASE + "/coche"), tokenOf("drdupcoche"), cocheBody("4444DDD"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("La matrícula 4444DDD ya está registrada"));
    }

    @Test
    void anadirCocheConMatriculaInvalidaDevuelve400() throws Exception {
        persistMedico("drinv", "Dr. Inv", "COL-I");
        String bearer = tokenOf("drinv");
        MvcResult r = perform(post(BASE + "/coche"), bearer, cocheBody(" ")).andExpect(status().isBadRequest()).andReturn();
        assertThat(json(r).get("fieldErrors").has("matricula")).isTrue();
        perform(post(BASE + "/coche"), bearer, cocheBody("X".repeat(21))).andExpect(status().isBadRequest());
        verifyNoInteractions(parkingClient);
    }

    @Test
    void sanitarioSinPerfilProfesionalRecibe404EnCoches() throws Exception {
        for (String bearer : new String[] {medicoToken(), enfermeroToken()}) {
            perform(post(BASE + "/coche"), bearer, cocheBody("5555EEE")).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message")
                            .value("No existe un perfil de profesional asociado al usuario autenticado"));
            perform(get(BASE + "/coche"), bearer, null).andExpect(status().isNotFound());
            perform(get(BASE + "/coche/dentro"), bearer, null).andExpect(status().isNotFound());
            perform(get(BASE + "/coche/historial"), bearer, null).andExpect(status().isNotFound());
            perform(delete(BASE + "/coche/5555EEE"), bearer, null).andExpect(status().isNotFound());
        }
        verifyNoInteractions(parkingClient);
    }

    @Test
    void obtenerCochesDevuelveLosDelProfesionalDelToken() throws Exception {
        Medico m = persistMedico("drlista", "Dr. Lista", "COL-LI");
        persistEnfermero("otraenf", "Enf. Otra");
        when(parkingClient.obtenerMatriculasPorProfesional(m.getId())).thenReturn(List.of(
                new MatriculaParkingResponse(1L, "1111AAA", m.getId()),
                new MatriculaParkingResponse(2L, "2222BBB", m.getId())));

        perform(get(BASE + "/coche"), tokenOf("drlista"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].matricula").value("1111AAA"))
                .andExpect(jsonPath("$[1].profesionalId").value(m.getId()));
        verify(parkingClient).obtenerMatriculasPorProfesional(m.getId());
    }

    @Test
    void obtenerCochesDentroYHistorialDelProfesionalDelToken() throws Exception {
        Enfermero e = persistEnfermero("enfhist", "Enf. Hist");
        LocalDateTime llegada = LocalDateTime.of(2026, 1, 10, 8, 30);
        LocalDateTime salida = LocalDateTime.of(2026, 1, 10, 16, 0);
        when(parkingClient.obtenerCochesDentroPorProfesional(e.getId())).thenReturn(List.of(
                new EstanciaParkingResponse(5L, "1111AAA", llegada, null)));
        when(parkingClient.obtenerHistorialPorProfesional(e.getId())).thenReturn(List.of(
                new EstanciaParkingResponse(4L, "1111AAA", llegada, salida),
                new EstanciaParkingResponse(5L, "1111AAA", llegada, null)));
        String bearer = tokenOf("enfhist");

        perform(get(BASE + "/coche/dentro"), bearer, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].matricula").value("1111AAA"))
                .andExpect(jsonPath("$[0].horaSalida").doesNotExist());
        perform(get(BASE + "/coche/historial"), bearer, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(4))
                .andExpect(jsonPath("$[0].horaSalida").exists());
        verify(parkingClient).obtenerCochesDentroPorProfesional(e.getId());
        verify(parkingClient).obtenerHistorialPorProfesional(e.getId());
    }

    @Test
    void obtenerCochesConFalloDeParkingDevuelve502() throws Exception {
        Medico m = persistMedico("drcaido", "Dr. Caído", "COL-CA");
        when(parkingClient.obtenerMatriculasPorProfesional(m.getId()))
                .thenThrow(new ParkingServiceException("Servicio de parking no disponible"));
        perform(get(BASE + "/coche"), tokenOf("drcaido"), null).andExpect(status().isBadGateway());
    }

    @Test
    void eliminarCochePropioDevuelve204() throws Exception {
        Medico m = persistMedico("drborra", "Dr. Borra", "COL-BO");
        when(parkingClient.obtenerMatriculasPorProfesional(m.getId())).thenReturn(List.of(
                new MatriculaParkingResponse(7L, "7777GGG", m.getId())));

        perform(delete(BASE + "/coche/7777ggg"), tokenOf("drborra"), null).andExpect(status().isNoContent());
        verify(parkingClient).eliminarMatricula(7L);
    }

    @Test
    void enfermeroNoPuedeBorrarCocheDeOtroProfesional() throws Exception {
        Medico duenio = persistMedico("drduenio", "Dr. Dueño", "COL-DU");
        Enfermero intruso = persistEnfermero("enfintruso", "Enf. Intrusa");
        when(parkingClient.obtenerMatriculasPorProfesional(duenio.getId())).thenReturn(List.of(
                new MatriculaParkingResponse(8L, "8888HHH", duenio.getId())));
        when(parkingClient.obtenerMatriculasPorProfesional(intruso.getId())).thenReturn(List.of());

        perform(delete(BASE + "/coche/8888HHH"), tokenOf("enfintruso"), null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        verify(parkingClient).obtenerMatriculasPorProfesional(intruso.getId());
        verify(parkingClient, never()).obtenerMatriculasPorProfesional(duenio.getId());
        verify(parkingClient, never()).eliminarMatricula(any());
    }
}
