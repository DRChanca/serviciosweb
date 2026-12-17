package com.example.clinica.controller;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PacienteControllerIntegrationTest {

    private static final String BASE = "/clinica/paciente";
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

    @BeforeEach
    void cleanDb() {
        // Orden hijas -> padres para respetar las FKs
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

    private String tokenFor(Usuario usuario) {
        return jwtService.generateToken(usuario);
    }

    private String tokenFor(String username, Rol rol) {
        return tokenFor(persistUser(username, rol));
    }

    private Paciente persistPaciente(String nombre, Usuario usuario) {
        return pacienteRepository.save(new Paciente(nombre, usuario));
    }

    private Map<String, Object> body(String nombre, Long usuarioId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("nombre", nombre);
        body.put("usuarioId", usuarioId);
        return body;
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return token == null ? builder : builder.header("Authorization", "Bearer " + token);
    }

    private MockHttpServletRequestBuilder withJson(MockHttpServletRequestBuilder builder, Object body)
            throws Exception {
        return builder.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
    }

    private MvcResult perform(MockHttpServletRequestBuilder builder, String token, int expectedStatus)
            throws Exception {
        return mockMvc.perform(auth(builder, token)).andExpect(status().is(expectedStatus)).andReturn();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static void assertNullField(JsonNode node, String field) {
        assertThat(node.get(field) == null || node.get(field).isNull())
                .as("campo '%s' debe ser null o no existir", field).isTrue();
    }

    // ---------- 401 ----------

    @Test
    void sinTokenTodosLosEndpointsDevuelven401() throws Exception {
        Paciente p = persistPaciente("Sin Token", null);
        String id = String.valueOf(p.getId());
        List<MockHttpServletRequestBuilder> requests = List.of(
                withJson(post(BASE), body("Nuevo", null)),
                get(BASE),
                get(BASE + "/me"),
                get(BASE + "/buscar").param("nombre", "sin"),
                get(BASE + "/" + id),
                withJson(put(BASE + "/" + id), body("Cambio", null)),
                delete(BASE + "/" + id));

        for (MockHttpServletRequestBuilder request : requests) {
            mockMvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401));
        }
        assertThat(pacienteRepository.count()).isEqualTo(1);
        assertThat(pacienteRepository.findById(p.getId()).orElseThrow().getNombre()).isEqualTo("Sin Token");
    }

    @Test
    void tokenInvalidoDevuelve401() throws Exception {
        mockMvc.perform(get(BASE).header("Authorization", "Bearer no-es-un-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    // ---------- CRUD sanitarios ----------

    @Test
    void crudCompletoConMedico() throws Exception {
        crudCompleto(tokenFor("drcrud", Rol.MEDICO));
    }

    @Test
    void crudCompletoConEnfermero() throws Exception {
        crudCompleto(tokenFor("enfcrud", Rol.ENFERMERO));
    }

    private void crudCompleto(String token) throws Exception {
        Usuario cuenta = persistUser("ana", Rol.PACIENTE);

        // POST con usuarioId
        JsonNode creado = json(perform(withJson(post(BASE), body("  Ana García  ", cuenta.getId())), token, 201));
        assertThat(creado.properties()).extracting(Map.Entry::getKey)
                .containsExactly("id", "nombre", "usuarioId");
        long anaId = creado.get("id").asLong();
        assertThat(creado.get("nombre").asString()).isEqualTo("Ana García");
        assertThat(creado.get("usuarioId").asLong()).isEqualTo(cuenta.getId());
        assertThat(pacienteRepository.findByUsuarioId(cuenta.getId()).orElseThrow().getId()).isEqualTo(anaId);

        // POST sin usuarioId
        JsonNode sinCuenta = json(perform(withJson(post(BASE), body("Luis Pérez", null)), token, 201));
        long luisId = sinCuenta.get("id").asLong();
        assertThat(sinCuenta.get("nombre").asString()).isEqualTo("Luis Pérez");
        assertNullField(sinCuenta, "usuarioId");
        assertThat(pacienteRepository.count()).isEqualTo(2);

        // GET /
        JsonNode todos = json(perform(get(BASE), token, 200));
        assertThat(todos.isArray()).isTrue();
        assertThat(todos.size()).isEqualTo(2);
        assertThat(todos.findValuesAsString("nombre")).containsExactlyInAnyOrder("Ana García", "Luis Pérez");

        // GET /buscar
        JsonNode encontrados = json(perform(get(BASE + "/buscar").param("nombre", "GARC"), token, 200));
        assertThat(encontrados.size()).isEqualTo(1);
        assertThat(encontrados.get(0).get("id").asLong()).isEqualTo(anaId);
        assertThat(encontrados.get(0).get("usuarioId").asLong()).isEqualTo(cuenta.getId());
        JsonNode vacio = json(perform(get(BASE + "/buscar").param("nombre", "zzz"), token, 200));
        assertThat(vacio.isArray()).isTrue();
        assertThat(vacio.size()).isZero();

        // GET /{id}
        mockMvc.perform(get(BASE + "/" + anaId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value((int) anaId))
                .andExpect(jsonPath("$.nombre").value("Ana García"))
                .andExpect(jsonPath("$.usuarioId").value(cuenta.getId().intValue()));

        // PUT /{id}: cambia nombre y desvincula la cuenta
        JsonNode actualizado = json(perform(withJson(put(BASE + "/" + anaId), body(" Ana G. López ", null)), token, 200));
        assertThat(actualizado.get("id").asLong()).isEqualTo(anaId);
        assertThat(actualizado.get("nombre").asString()).isEqualTo("Ana G. López");
        assertNullField(actualizado, "usuarioId");
        assertThat(pacienteRepository.existsByUsuarioId(cuenta.getId())).isFalse();

        // PUT /{id}: vincula la cuenta a Luis
        JsonNode vinculado = json(perform(withJson(put(BASE + "/" + luisId), body("Luis Pérez", cuenta.getId())), token, 200));
        assertThat(vinculado.get("usuarioId").asLong()).isEqualTo(cuenta.getId());
        assertThat(pacienteRepository.findByUsuarioId(cuenta.getId()).orElseThrow().getId()).isEqualTo(luisId);

        // DELETE /{id}
        MvcResult borrado = perform(delete(BASE + "/" + anaId), token, 204);
        assertThat(borrado.getResponse().getContentAsString()).isEmpty();
        assertThat(pacienteRepository.existsById(anaId)).isFalse();
        assertThat(pacienteRepository.count()).isEqualTo(1);
        perform(get(BASE + "/" + anaId), token, 404);
        // la cuenta de usuario no se borra con el paciente
        assertThat(usuarioRepository.existsById(cuenta.getId())).isTrue();
    }

    // ---------- /me ----------

    @Test
    void mePacienteDevuelveSuPerfil() throws Exception {
        Usuario cuenta = persistUser("yo", Rol.PACIENTE);
        Paciente propio = persistPaciente("Yo Mismo", cuenta);
        persistPaciente("Otro", persistUser("otro", Rol.PACIENTE));

        mockMvc.perform(get(BASE + "/me").header("Authorization", "Bearer " + tokenFor(cuenta)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(propio.getId().intValue()))
                .andExpect(jsonPath("$.nombre").value("Yo Mismo"))
                .andExpect(jsonPath("$.usuarioId").value(cuenta.getId().intValue()));
    }

    @Test
    void mePacienteSinEntidadPacienteDevuelve404() throws Exception {
        Usuario cuenta = persistUser("huerfano", Rol.PACIENTE);

        mockMvc.perform(get(BASE + "/me").header("Authorization", "Bearer " + tokenFor(cuenta)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message")
                        .value("No existe paciente vinculado al usuario con id " + cuenta.getId()));
    }

    @Test
    void meConMedicoOEnfermeroDevuelve403() throws Exception {
        for (String token : List.of(tokenFor("drme", Rol.MEDICO), tokenFor("enfme", Rol.ENFERMERO))) {
            mockMvc.perform(get(BASE + "/me").header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
        }
    }

    // ---------- GET /{id} como PACIENTE ----------

    @Test
    void pacienteOwnerPuedeVerSuPerfilPorId() throws Exception {
        Usuario cuenta = persistUser("owner", Rol.PACIENTE);
        Paciente propio = persistPaciente("Owner", cuenta);

        mockMvc.perform(get(BASE + "/" + propio.getId()).header("Authorization", "Bearer " + tokenFor(cuenta)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(propio.getId().intValue()))
                .andExpect(jsonPath("$.nombre").value("Owner"))
                .andExpect(jsonPath("$.usuarioId").value(cuenta.getId().intValue()));
    }

    @Test
    void pacienteNoPuedeVerPerfilAjenoNiIdInexistente() throws Exception {
        Usuario cuenta = persistUser("curioso", Rol.PACIENTE);
        Paciente propio = persistPaciente("Curioso", cuenta);
        Paciente ajeno = persistPaciente("Ajeno", persistUser("ajeno", Rol.PACIENTE));
        Paciente sinCuenta = persistPaciente("Sin Cuenta", null);
        String token = tokenFor(cuenta);

        for (Long id : List.of(ajeno.getId(), sinCuenta.getId(), propio.getId() + 9999)) {
            mockMvc.perform(get(BASE + "/" + id).header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403))
                    .andExpect(jsonPath("$.nombre").doesNotExist());
        }
    }

    @Test
    void pacienteSinEntidadNoPuedeVerNingunPerfilPorId() throws Exception {
        Paciente otro = persistPaciente("Otro", null);
        String token = tokenFor("sinperfil", Rol.PACIENTE);

        perform(get(BASE + "/" + otro.getId()), token, 403);
    }

    // ---------- PACIENTE bloqueado ----------

    @Test
    void pacienteNoPuedeListarBuscarCrearActualizarNiBorrar() throws Exception {
        Usuario cuenta = persistUser("bloqueado", Rol.PACIENTE);
        Paciente propio = persistPaciente("Bloqueado", cuenta);
        String token = tokenFor(cuenta);
        String id = String.valueOf(propio.getId());

        List<MockHttpServletRequestBuilder> requests = List.of(
                get(BASE),
                get(BASE + "/buscar").param("nombre", "blo"),
                withJson(post(BASE), body("Intruso", null)),
                withJson(put(BASE + "/" + id), body("Renombrado", cuenta.getId())),
                delete(BASE + "/" + id));

        for (MockHttpServletRequestBuilder request : requests) {
            mockMvc.perform(auth(request, token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403))
                    .andExpect(jsonPath("$.message").value("No tiene permisos para acceder a este recurso"));
        }

        assertThat(pacienteRepository.count()).isEqualTo(1);
        Paciente intacto = pacienteRepository.findById(propio.getId()).orElseThrow();
        assertThat(intacto.getNombre()).isEqualTo("Bloqueado");
    }

    // ---------- 400 ----------

    @Test
    void crearOActualizarConNombreVacioONuloDevuelve400() throws Exception {
        String token = tokenFor("drval", Rol.MEDICO);
        Paciente existente = persistPaciente("Existente", null);

        for (String nombre : new String[] {null, "", "   "}) {
            MvcResult r = perform(withJson(post(BASE), body(nombre, null)), token, 400);
            assertThat(json(r).get("fieldErrors").get("nombre").asString())
                    .isEqualTo("El nombre del paciente es obligatorio");

            MvcResult u = perform(withJson(put(BASE + "/" + existente.getId()), body(nombre, null)), token, 400);
            assertThat(json(u).get("fieldErrors").has("nombre")).isTrue();
        }
        assertThat(pacienteRepository.count()).isEqualTo(1);
        assertThat(pacienteRepository.findById(existente.getId()).orElseThrow().getNombre()).isEqualTo("Existente");
    }

    @Test
    void crearConNombreDemasiadoLargoDevuelve400() throws Exception {
        String token = tokenFor("enfval", Rol.ENFERMERO);

        MvcResult r = perform(withJson(post(BASE), body("x".repeat(151), null)), token, 400);
        assertThat(json(r).get("fieldErrors").get("nombre").asString())
                .isEqualTo("El nombre no puede superar 150 caracteres");
        assertThat(pacienteRepository.count()).isZero();

        perform(withJson(post(BASE), body("x".repeat(150), null)), token, 201);
    }

    @Test
    void crearConJsonMalFormadoDevuelve400() throws Exception {
        String token = tokenFor("drjson", Rol.MEDICO);
        mockMvc.perform(post(BASE).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{malformado"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void buscarSinParametroNombreDevuelve400() throws Exception {
        String token = tokenFor("drbuscar", Rol.MEDICO);

        MvcResult r = perform(get(BASE + "/buscar"), token, 400);
        assertThat(json(r).get("message").asString()).isEqualTo("Falta el parámetro obligatorio 'nombre'");

        MvcResult blank = perform(get(BASE + "/buscar").param("nombre", "   "), token, 400);
        assertThat(json(blank).get("message").asString()).isEqualTo("El nombre del paciente es obligatorio");
    }

    @Test
    void idNoNumericoDevuelve400() throws Exception {
        String token = tokenFor("drid", Rol.MEDICO);
        MvcResult r = perform(get(BASE + "/abc"), token, 400);
        assertThat(json(r).get("message").asString()).contains("'id'");
    }

    @Test
    void usuarioIdConRolNoPacienteDevuelve400() throws Exception {
        String token = tokenFor("drrol", Rol.MEDICO);
        Usuario medico = persistUser("otromedico", Rol.MEDICO);
        Usuario enfermero = persistUser("otroenf", Rol.ENFERMERO);
        Paciente existente = persistPaciente("Existente", null);

        for (Usuario u : List.of(medico, enfermero)) {
            MvcResult r = perform(withJson(post(BASE), body("Paciente", u.getId())), token, 400);
            assertThat(json(r).get("message").asString())
                    .isEqualTo("El usuario con id " + u.getId() + " no tiene rol PACIENTE");

            MvcResult up = perform(withJson(put(BASE + "/" + existente.getId()), body("Cambio", u.getId())), token, 400);
            assertThat(json(up).get("message").asString())
                    .isEqualTo("El usuario con id " + u.getId() + " no tiene rol PACIENTE");
        }
        assertThat(pacienteRepository.count()).isEqualTo(1);
        assertThat(pacienteRepository.findById(existente.getId()).orElseThrow().getNombre()).isEqualTo("Existente");
    }

    // ---------- 404 ----------

    @Test
    void idInexistenteDevuelve404ParaSanitarios() throws Exception {
        for (String token : List.of(tokenFor("dr404", Rol.MEDICO), tokenFor("enf404", Rol.ENFERMERO))) {
            long inexistente = 987654L;
            String msg = "No existe el paciente con id " + inexistente;

            assertThat(json(perform(get(BASE + "/" + inexistente), token, 404)).get("message").asString())
                    .isEqualTo(msg);
            assertThat(json(perform(withJson(put(BASE + "/" + inexistente), body("X", null)), token, 404))
                    .get("message").asString()).isEqualTo(msg);
            assertThat(json(perform(delete(BASE + "/" + inexistente), token, 404)).get("message").asString())
                    .isEqualTo(msg);
        }
    }

    @Test
    void usuarioIdInexistenteDevuelve404() throws Exception {
        String token = tokenFor("drusr404", Rol.ENFERMERO);
        Paciente existente = persistPaciente("Existente", null);
        long inexistente = 555555L;

        MvcResult r = perform(withJson(post(BASE), body("Nuevo", inexistente)), token, 404);
        assertThat(json(r).get("message").asString()).isEqualTo("No existe el usuario con id " + inexistente);

        MvcResult u = perform(withJson(put(BASE + "/" + existente.getId()), body("Nuevo", inexistente)), token, 404);
        assertThat(json(u).get("message").asString()).isEqualTo("No existe el usuario con id " + inexistente);

        assertThat(pacienteRepository.count()).isEqualTo(1);
    }

    // ---------- 409 ----------

    @Test
    void usuarioIdYaVinculadoDevuelve409() throws Exception {
        String token = tokenFor("dr409", Rol.MEDICO);
        Usuario cuenta = persistUser("vinculado", Rol.PACIENTE);
        Paciente titular = persistPaciente("Titular", cuenta);
        Paciente otro = persistPaciente("Otro", null);
        String msg = "El usuario con id " + cuenta.getId() + " ya está vinculado a otro paciente";

        MvcResult r = perform(withJson(post(BASE), body("Duplicado", cuenta.getId())), token, 409);
        assertThat(json(r).get("status").asInt()).isEqualTo(409);
        assertThat(json(r).get("message").asString()).isEqualTo(msg);

        MvcResult u = perform(withJson(put(BASE + "/" + otro.getId()), body("Otro", cuenta.getId())), token, 409);
        assertThat(json(u).get("message").asString()).isEqualTo(msg);

        assertThat(pacienteRepository.count()).isEqualTo(2);
        assertThat(pacienteRepository.findByUsuarioId(cuenta.getId()).orElseThrow().getId())
                .isEqualTo(titular.getId());

        // Re-vincular la misma cuenta al mismo paciente no es conflicto
        perform(withJson(put(BASE + "/" + titular.getId()), body("Titular Renombrado", cuenta.getId())), token, 200);
    }
}
