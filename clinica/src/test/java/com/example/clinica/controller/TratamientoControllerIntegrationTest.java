package com.example.clinica.controller;

import com.example.clinica.model.Enfermero;
import com.example.clinica.model.EstadoTratamiento;
import com.example.clinica.model.Medico;
import com.example.clinica.model.Paciente;
import com.example.clinica.model.Rol;
import com.example.clinica.model.Tratamiento;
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
import java.util.ArrayList;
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
class TratamientoControllerIntegrationTest {

    private static final String BASE = "/clinica/tratamiento";
    private static final String PASSWORD = "Password123!";
    private static final long MISSING_ID = 999_999L;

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

    private Medico medico;
    private Enfermero enfermero;
    private Paciente paciente1;
    private Paciente paciente2;
    private String medicoToken;
    private String enfermeroToken;
    private String paciente1Token;
    private String paciente2Token;
    private String medicoSinPerfilToken;
    private String pacienteSinPerfilToken;

    @BeforeEach
    void cleanDb() {
        // Orden hijas -> padres para respetar las FKs (JOINED: medicos/enfermeros referencian profesionales)
        citaRepository.deleteAllInBatch();
        tratamientoRepository.deleteAllInBatch();
        nominaRepository.deleteAllInBatch();
        pacienteRepository.deleteAllInBatch();
        medicoRepository.deleteAllInBatch();
        enfermeroRepository.deleteAllInBatch();
        profesionalRepository.deleteAllInBatch();
        usuarioRepository.deleteAllInBatch();

        Usuario uMedico = persistUser("medico", Rol.MEDICO);
        medico = medicoRepository.save(new Medico("Dr. House", uMedico, "COL-1"));
        medicoToken = jwtService.generateToken(uMedico);

        Usuario uEnfermero = persistUser("enfermero", Rol.ENFERMERO);
        enfermero = enfermeroRepository.save(new Enfermero("Sara Gil", uEnfermero));
        enfermeroToken = jwtService.generateToken(uEnfermero);

        Usuario uPac1 = persistUser("paciente1", Rol.PACIENTE);
        paciente1 = pacienteRepository.save(new Paciente("Ana", uPac1));
        paciente1Token = jwtService.generateToken(uPac1);

        Usuario uPac2 = persistUser("paciente2", Rol.PACIENTE);
        paciente2 = pacienteRepository.save(new Paciente("Luis", uPac2));
        paciente2Token = jwtService.generateToken(uPac2);

        medicoSinPerfilToken = jwtService.generateToken(persistUser("medsinperfil", Rol.MEDICO));
        pacienteSinPerfilToken = jwtService.generateToken(persistUser("pacsinperfil", Rol.PACIENTE));
    }

    // ---------- helpers ----------

    private Usuario persistUser(String username, Rol rol) {
        return usuarioRepository.save(new Usuario(username, passwordEncoder.encode(PASSWORD), rol));
    }

    private Tratamiento persistTratamiento(String nombre, Paciente paciente, EstadoTratamiento estado) {
        Tratamiento t = new Tratamiento(nombre, medico, paciente);
        t.setEstado(estado);
        return tratamientoRepository.save(t);
    }

    private Tratamiento persistTratamiento(String nombre, Enfermero prof, Paciente paciente, EstadoTratamiento estado) {
        Tratamiento t = new Tratamiento(nombre, prof, paciente);
        t.setEstado(estado);
        return tratamientoRepository.save(t);
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header("Authorization", "Bearer " + token);
    }

    private MockHttpServletRequestBuilder withJson(MockHttpServletRequestBuilder builder, Object body)
            throws Exception {
        return builder.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
    }

    private MvcResult perform(MockHttpServletRequestBuilder builder, int expectedStatus) throws Exception {
        return mockMvc.perform(builder).andExpect(status().is(expectedStatus)).andReturn();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private List<Long> ids(MvcResult result) throws Exception {
        JsonNode array = json(result);
        assertThat(array.isArray()).isTrue();
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            ids.add(array.get(i).get("id").asLong());
        }
        return ids;
    }

    private Map<String, Object> createBody(String nombre, Long pacienteId, String estado) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("nombre", nombre);
        body.put("pacienteId", pacienteId);
        if (estado != null) {
            body.put("estado", estado);
        }
        return body;
    }

    private Map<String, Object> updateBody(String nombre, Long profesionalId, Long pacienteId, String estado) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("nombre", nombre);
        if (profesionalId != null) {
            body.put("profesionalId", profesionalId);
        }
        body.put("pacienteId", pacienteId);
        body.put("estado", estado);
        return body;
    }

    // ---------- 401 sin token ----------

    @Test
    void todosLosEndpointsSinTokenDevuelven401() throws Exception {
        Tratamiento t = persistTratamiento("Fisio", paciente1, EstadoTratamiento.EN_CURSO);
        List<MockHttpServletRequestBuilder> requests = List.of(
                withJson(post(BASE), createBody("X", paciente1.getId(), null)),
                get(BASE),
                get(BASE).param("estado", "EN_CURSO"),
                get(BASE + "/" + t.getId()),
                get(BASE + "/paciente/" + paciente1.getId()),
                get(BASE + "/profesional/" + medico.getId()),
                withJson(put(BASE + "/" + t.getId()), updateBody("X", null, paciente1.getId(), "PARADO")),
                delete(BASE + "/" + t.getId()));
        for (MockHttpServletRequestBuilder request : requests) {
            mockMvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401));
        }
        assertThat(tratamientoRepository.count()).isEqualTo(1);
    }

    @Test
    void tokenInvalidoDevuelve401() throws Exception {
        perform(auth(get(BASE), "no-es-un-jwt"), 401);
    }

    // ---------- POST ----------

    @Test
    void postComoMedicoCreaConProfesionalDelJwtYEstadoPorDefecto() throws Exception {
        MvcResult r = perform(auth(withJson(post(BASE), createBody("  Rehabilitación  ", paciente1.getId(), null)),
                medicoToken), 201);
        JsonNode json = json(r);
        assertThat(json.properties()).extracting(Map.Entry::getKey)
                .containsExactly("id", "nombre", "profesionalId", "pacienteId", "estado");
        assertThat(json.get("id").isNumber()).isTrue();
        assertThat(json.get("nombre").asString()).isEqualTo("Rehabilitación");
        assertThat(json.get("profesionalId").asLong()).isEqualTo(medico.getId());
        assertThat(json.get("pacienteId").asLong()).isEqualTo(paciente1.getId());
        assertThat(json.get("estado").asString()).isEqualTo("EN_CURSO");

        Tratamiento stored = tratamientoRepository.findById(json.get("id").asLong()).orElseThrow();
        assertThat(stored.getEstado()).isEqualTo(EstadoTratamiento.EN_CURSO);
        assertThat(tratamientoRepository.findByProfesionalId(medico.getId())).hasSize(1);
    }

    @Test
    void postComoEnfermeroCreaConProfesionalDelJwtYEstadoExplicito() throws Exception {
        MvcResult r = perform(auth(withJson(post(BASE), createBody("Curas", paciente2.getId(), "PARADO")),
                enfermeroToken), 201);
        JsonNode json = json(r);
        assertThat(json.get("profesionalId").asLong()).isEqualTo(enfermero.getId());
        assertThat(json.get("pacienteId").asLong()).isEqualTo(paciente2.getId());
        assertThat(json.get("estado").asString()).isEqualTo("PARADO");
        assertThat(tratamientoRepository.findByProfesionalId(enfermero.getId())).hasSize(1);
    }

    @Test
    void postIgnoraProfesionalIdEnviadoEnElBody() throws Exception {
        Map<String, Object> body = createBody("Curas", paciente1.getId(), "FINALIZADO");
        body.put("profesionalId", enfermero.getId());
        MvcResult r = perform(auth(withJson(post(BASE), body), medicoToken), 201);
        assertThat(json(r).get("profesionalId").asLong()).isEqualTo(medico.getId());
    }

    @Test
    void postComoPacienteDevuelve403() throws Exception {
        perform(auth(withJson(post(BASE), createBody("Curas", paciente1.getId(), null)), paciente1Token), 403);
        assertThat(tratamientoRepository.count()).isZero();
    }

    @Test
    void postConPacienteInexistenteDevuelve404() throws Exception {
        MvcResult r = perform(auth(withJson(post(BASE), createBody("Curas", MISSING_ID, null)), medicoToken), 404);
        assertThat(json(r).get("message").asString()).isEqualTo("No existe el paciente con id " + MISSING_ID);
        assertThat(tratamientoRepository.count()).isZero();
    }

    @Test
    void postComoSanitarioSinPerfilDevuelve404() throws Exception {
        MvcResult r = perform(auth(withJson(post(BASE), createBody("Curas", paciente1.getId(), null)),
                medicoSinPerfilToken), 404);
        assertThat(json(r).get("message").asString())
                .isEqualTo("No existe un perfil de profesional asociado al usuario autenticado");
        assertThat(tratamientoRepository.count()).isZero();
    }

    @Test
    void postConNombreVacioOPacienteNuloDevuelve400() throws Exception {
        MvcResult r = perform(auth(withJson(post(BASE), createBody("   ", null, null)), medicoToken), 400);
        JsonNode fieldErrors = json(r).get("fieldErrors");
        assertThat(fieldErrors.get("nombre").asString()).isEqualTo("El nombre del tratamiento es obligatorio");
        assertThat(fieldErrors.get("pacienteId").asString()).isEqualTo("El pacienteId es obligatorio");

        MvcResult largo = perform(auth(withJson(post(BASE), createBody("x".repeat(151), paciente1.getId(), null)),
                enfermeroToken), 400);
        assertThat(json(largo).get("fieldErrors").has("nombre")).isTrue();
        assertThat(tratamientoRepository.count()).isZero();
    }

    @Test
    void postConBodyVacioOEstadoInvalidoDevuelve400() throws Exception {
        MvcResult vacio = perform(auth(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{}"),
                medicoToken), 400);
        assertThat(json(vacio).get("fieldErrors").has("nombre")).isTrue();
        assertThat(json(vacio).get("fieldErrors").has("pacienteId")).isTrue();

        perform(auth(post(BASE).contentType(MediaType.APPLICATION_JSON).content(""), medicoToken), 400);
        perform(auth(withJson(post(BASE), createBody("Curas", paciente1.getId(), "INVENTADO")), medicoToken), 400);
        perform(auth(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{malformado"), medicoToken), 400);
        assertThat(tratamientoRepository.count()).isZero();
    }

    // ---------- GET / ----------

    @Test
    void getAllComoPacienteSoloDevuelveLosSuyos() throws Exception {
        Tratamiento p1a = persistTratamiento("A", paciente1, EstadoTratamiento.EN_CURSO);
        Tratamiento p1b = persistTratamiento("B", enfermero, paciente1, EstadoTratamiento.FINALIZADO);
        persistTratamiento("C", paciente2, EstadoTratamiento.EN_CURSO);

        assertThat(ids(perform(auth(get(BASE), paciente1Token), 200)))
                .containsExactlyInAnyOrder(p1a.getId(), p1b.getId());
        assertThat(ids(perform(auth(get(BASE).param("estado", "FINALIZADO"), paciente1Token), 200)))
                .containsExactly(p1b.getId());
        assertThat(ids(perform(auth(get(BASE).param("estado", "PARADO"), paciente1Token), 200))).isEmpty();
    }

    @Test
    void getAllComoPacienteSinPerfilDevuelve404() throws Exception {
        perform(auth(get(BASE), pacienteSinPerfilToken), 404);
    }

    @Test
    void getAllComoSanitarioDevuelveTodosOFiltrados() throws Exception {
        Tratamiento a = persistTratamiento("A", paciente1, EstadoTratamiento.EN_CURSO);
        Tratamiento b = persistTratamiento("B", enfermero, paciente1, EstadoTratamiento.FINALIZADO);
        Tratamiento c = persistTratamiento("C", paciente2, EstadoTratamiento.EN_CURSO);

        for (String token : List.of(medicoToken, enfermeroToken)) {
            MvcResult all = perform(auth(get(BASE), token), 200);
            assertThat(ids(all)).containsExactlyInAnyOrder(a.getId(), b.getId(), c.getId());
            assertThat(ids(perform(auth(get(BASE).param("estado", "EN_CURSO"), token), 200)))
                    .containsExactlyInAnyOrder(a.getId(), c.getId());
            assertThat(ids(perform(auth(get(BASE).param("estado", "FINALIZADO"), token), 200)))
                    .containsExactly(b.getId());
            assertThat(ids(perform(auth(get(BASE).param("estado", "PARADO"), token), 200))).isEmpty();
        }

        JsonNode first = null;
        JsonNode array = json(perform(auth(get(BASE), medicoToken), 200));
        for (int i = 0; i < array.size(); i++) {
            if (array.get(i).get("id").asLong() == b.getId()) {
                first = array.get(i);
            }
        }
        assertThat(first).isNotNull();
        assertThat(first.get("profesionalId").asLong()).isEqualTo(enfermero.getId());
        assertThat(first.get("pacienteId").asLong()).isEqualTo(paciente1.getId());
        assertThat(first.get("nombre").asString()).isEqualTo("B");
    }

    @Test
    void getAllConEstadoInvalidoDevuelve400() throws Exception {
        for (String token : List.of(medicoToken, paciente1Token)) {
            mockMvc.perform(auth(get(BASE).param("estado", "INVENTADO"), token))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Parámetro 'estado' con formato o valor no válido"));
        }
    }

    // ---------- GET /{id} ----------

    @Test
    void getByIdComoSanitarioDevuelveCualquiera() throws Exception {
        Tratamiento t = persistTratamiento("Fisio", paciente2, EstadoTratamiento.PARADO);
        for (String token : List.of(medicoToken, enfermeroToken)) {
            mockMvc.perform(auth(get(BASE + "/" + t.getId()), token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(t.getId()))
                    .andExpect(jsonPath("$.nombre").value("Fisio"))
                    .andExpect(jsonPath("$.profesionalId").value(medico.getId()))
                    .andExpect(jsonPath("$.pacienteId").value(paciente2.getId()))
                    .andExpect(jsonPath("$.estado").value("PARADO"));
        }
    }

    @Test
    void getByIdComoPacienteSoloEnLosSuyos() throws Exception {
        Tratamiento propio = persistTratamiento("Propio", paciente1, EstadoTratamiento.EN_CURSO);
        Tratamiento ajeno = persistTratamiento("Ajeno", paciente2, EstadoTratamiento.EN_CURSO);

        mockMvc.perform(auth(get(BASE + "/" + propio.getId()), paciente1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(propio.getId()));
        perform(auth(get(BASE + "/" + ajeno.getId()), paciente1Token), 403);
        perform(auth(get(BASE + "/" + MISSING_ID), paciente1Token), 403);
        perform(auth(get(BASE + "/" + propio.getId()), pacienteSinPerfilToken), 403);
    }

    @Test
    void getByIdInexistenteComoSanitarioDevuelve404() throws Exception {
        for (String token : List.of(medicoToken, enfermeroToken)) {
            MvcResult r = perform(auth(get(BASE + "/" + MISSING_ID), token), 404);
            assertThat(json(r).get("message").asString()).isEqualTo("No existe el tratamiento con id " + MISSING_ID);
        }
    }

    @Test
    void getByIdNoNumericoDevuelve400() throws Exception {
        perform(auth(get(BASE + "/abc"), medicoToken), 400);
    }

    // ---------- GET /paciente/{id} ----------

    @Test
    void getByPacienteComoSanitarioConYSinEstado() throws Exception {
        Tratamiento a = persistTratamiento("A", paciente1, EstadoTratamiento.EN_CURSO);
        Tratamiento b = persistTratamiento("B", enfermero, paciente1, EstadoTratamiento.FINALIZADO);
        persistTratamiento("C", paciente2, EstadoTratamiento.EN_CURSO);

        for (String token : List.of(medicoToken, enfermeroToken)) {
            assertThat(ids(perform(auth(get(BASE + "/paciente/" + paciente1.getId()), token), 200)))
                    .containsExactlyInAnyOrder(a.getId(), b.getId());
            assertThat(ids(perform(auth(get(BASE + "/paciente/" + paciente1.getId())
                    .param("estado", "EN_CURSO"), token), 200)))
                    .containsExactly(a.getId());
            assertThat(ids(perform(auth(get(BASE + "/paciente/" + MISSING_ID), token), 200))).isEmpty();
        }
    }

    @Test
    void getByPacienteComoPacienteSoloLosSuyos() throws Exception {
        Tratamiento a = persistTratamiento("A", paciente1, EstadoTratamiento.EN_CURSO);
        Tratamiento b = persistTratamiento("B", paciente1, EstadoTratamiento.PARADO);
        persistTratamiento("C", paciente2, EstadoTratamiento.EN_CURSO);

        assertThat(ids(perform(auth(get(BASE + "/paciente/" + paciente1.getId()), paciente1Token), 200)))
                .containsExactlyInAnyOrder(a.getId(), b.getId());
        assertThat(ids(perform(auth(get(BASE + "/paciente/" + paciente1.getId())
                .param("estado", "PARADO"), paciente1Token), 200)))
                .containsExactly(b.getId());

        perform(auth(get(BASE + "/paciente/" + paciente2.getId()), paciente1Token), 403);
        perform(auth(get(BASE + "/paciente/" + paciente2.getId()).param("estado", "EN_CURSO"), paciente1Token), 403);
        perform(auth(get(BASE + "/paciente/" + MISSING_ID), paciente1Token), 403);
        perform(auth(get(BASE + "/paciente/" + paciente1.getId()), paciente2Token), 403);
    }

    @Test
    void getByPacienteConEstadoInvalidoDevuelve400() throws Exception {
        perform(auth(get(BASE + "/paciente/" + paciente1.getId()).param("estado", "XX"), medicoToken), 400);
    }

    // ---------- GET /profesional/{id} ----------

    @Test
    void getByProfesionalComoSanitarioDevuelve200() throws Exception {
        Tratamiento a = persistTratamiento("A", paciente1, EstadoTratamiento.EN_CURSO);
        Tratamiento b = persistTratamiento("B", paciente2, EstadoTratamiento.FINALIZADO);
        Tratamiento c = persistTratamiento("C", enfermero, paciente1, EstadoTratamiento.EN_CURSO);

        for (String token : List.of(medicoToken, enfermeroToken)) {
            assertThat(ids(perform(auth(get(BASE + "/profesional/" + medico.getId()), token), 200)))
                    .containsExactlyInAnyOrder(a.getId(), b.getId());
            assertThat(ids(perform(auth(get(BASE + "/profesional/" + enfermero.getId()), token), 200)))
                    .containsExactly(c.getId());
            assertThat(ids(perform(auth(get(BASE + "/profesional/" + MISSING_ID), token), 200))).isEmpty();
        }
    }

    @Test
    void getByProfesionalComoPacienteDevuelve403() throws Exception {
        persistTratamiento("A", paciente1, EstadoTratamiento.EN_CURSO);
        perform(auth(get(BASE + "/profesional/" + medico.getId()), paciente1Token), 403);
    }

    // ---------- PUT ----------

    @Test
    void putComoMedicoIndicandoProfesionalId() throws Exception {
        Tratamiento t = persistTratamiento("Fisio", paciente1, EstadoTratamiento.EN_CURSO);
        MvcResult r = perform(auth(withJson(put(BASE + "/" + t.getId()),
                updateBody("  Fisio intensiva ", enfermero.getId(), paciente2.getId(), "FINALIZADO")),
                medicoToken), 200);
        JsonNode json = json(r);
        assertThat(json.get("id").asLong()).isEqualTo(t.getId());
        assertThat(json.get("nombre").asString()).isEqualTo("Fisio intensiva");
        assertThat(json.get("profesionalId").asLong()).isEqualTo(enfermero.getId());
        assertThat(json.get("pacienteId").asLong()).isEqualTo(paciente2.getId());
        assertThat(json.get("estado").asString()).isEqualTo("FINALIZADO");

        assertThat(tratamientoRepository.findByProfesionalId(enfermero.getId()))
                .extracting(Tratamiento::getId).containsExactly(t.getId());
        assertThat(tratamientoRepository.findByPacienteIdAndEstado(paciente2.getId(), EstadoTratamiento.FINALIZADO))
                .extracting(Tratamiento::getId).containsExactly(t.getId());
    }

    @Test
    void putComoEnfermeroOmitiendoProfesionalIdUsaElDelJwt() throws Exception {
        Tratamiento t = persistTratamiento("Fisio", paciente1, EstadoTratamiento.EN_CURSO);
        MvcResult r = perform(auth(withJson(put(BASE + "/" + t.getId()),
                updateBody("Curas", null, paciente1.getId(), "PARADO")), enfermeroToken), 200);
        assertThat(json(r).get("profesionalId").asLong()).isEqualTo(enfermero.getId());
        assertThat(json(r).get("estado").asString()).isEqualTo("PARADO");
        assertThat(tratamientoRepository.findByProfesionalId(enfermero.getId())).hasSize(1);
        assertThat(tratamientoRepository.findByProfesionalId(medico.getId())).isEmpty();
    }

    @Test
    void putComoMedicoOmitiendoProfesionalIdUsaElDelJwt() throws Exception {
        Tratamiento t = persistTratamiento("Curas", enfermero, paciente1, EstadoTratamiento.EN_CURSO);
        MvcResult r = perform(auth(withJson(put(BASE + "/" + t.getId()),
                updateBody("Curas", null, paciente1.getId(), "EN_CURSO")), medicoToken), 200);
        assertThat(json(r).get("profesionalId").asLong()).isEqualTo(medico.getId());
    }

    @Test
    void putComoEnfermeroIndicandoProfesionalId() throws Exception {
        Tratamiento t = persistTratamiento("Curas", enfermero, paciente1, EstadoTratamiento.EN_CURSO);
        MvcResult r = perform(auth(withJson(put(BASE + "/" + t.getId()),
                updateBody("Curas", medico.getId(), paciente1.getId(), "FINALIZADO")), enfermeroToken), 200);
        assertThat(json(r).get("profesionalId").asLong()).isEqualTo(medico.getId());
    }

    @Test
    void putComoPacienteDevuelve403() throws Exception {
        Tratamiento t = persistTratamiento("Fisio", paciente1, EstadoTratamiento.EN_CURSO);
        perform(auth(withJson(put(BASE + "/" + t.getId()),
                updateBody("Hackeado", medico.getId(), paciente1.getId(), "FINALIZADO")), paciente1Token), 403);
        Tratamiento stored = tratamientoRepository.findById(t.getId()).orElseThrow();
        assertThat(stored.getNombre()).isEqualTo("Fisio");
        assertThat(stored.getEstado()).isEqualTo(EstadoTratamiento.EN_CURSO);
    }

    @Test
    void putConRecursosInexistentesDevuelve404() throws Exception {
        Tratamiento t = persistTratamiento("Fisio", paciente1, EstadoTratamiento.EN_CURSO);
        MvcResult noTrat = perform(auth(withJson(put(BASE + "/" + MISSING_ID),
                updateBody("X", null, paciente1.getId(), "PARADO")), medicoToken), 404);
        assertThat(json(noTrat).get("message").asString()).isEqualTo("No existe el tratamiento con id " + MISSING_ID);

        MvcResult noProf = perform(auth(withJson(put(BASE + "/" + t.getId()),
                updateBody("X", MISSING_ID, paciente1.getId(), "PARADO")), medicoToken), 404);
        assertThat(json(noProf).get("message").asString()).isEqualTo("No existe el profesional con id " + MISSING_ID);

        MvcResult noPac = perform(auth(withJson(put(BASE + "/" + t.getId()),
                updateBody("X", null, MISSING_ID, "PARADO")), enfermeroToken), 404);
        assertThat(json(noPac).get("message").asString()).isEqualTo("No existe el paciente con id " + MISSING_ID);

        perform(auth(withJson(put(BASE + "/" + t.getId()),
                updateBody("X", null, paciente1.getId(), "PARADO")), medicoSinPerfilToken), 404);

        assertThat(tratamientoRepository.findById(t.getId()).orElseThrow().getNombre()).isEqualTo("Fisio");
    }

    @Test
    void putConDatosInvalidosDevuelve400() throws Exception {
        Tratamiento t = persistTratamiento("Fisio", paciente1, EstadoTratamiento.EN_CURSO);
        MvcResult vacio = perform(auth(put(BASE + "/" + t.getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{}"), medicoToken), 400);
        JsonNode fieldErrors = json(vacio).get("fieldErrors");
        assertThat(fieldErrors.get("nombre").asString()).isEqualTo("El nombre del tratamiento es obligatorio");
        assertThat(fieldErrors.get("pacienteId").asString()).isEqualTo("El pacienteId es obligatorio");
        assertThat(fieldErrors.get("estado").asString()).isEqualTo("El estado del tratamiento es obligatorio");
        assertThat(fieldErrors.has("profesionalId")).isFalse();

        perform(auth(withJson(put(BASE + "/" + t.getId()),
                updateBody("X", null, paciente1.getId(), "INVENTADO")), medicoToken), 400);
        perform(auth(withJson(put(BASE + "/" + t.getId()),
                updateBody("x".repeat(151), null, paciente1.getId(), "PARADO")), enfermeroToken), 400);
        perform(auth(put(BASE + "/" + t.getId()).contentType(MediaType.APPLICATION_JSON).content(""),
                medicoToken), 400);

        assertThat(tratamientoRepository.findById(t.getId()).orElseThrow().getNombre()).isEqualTo("Fisio");
    }

    // ---------- DELETE ----------

    @Test
    void deleteComoMedicoYEnfermeroDevuelve204() throws Exception {
        Tratamiento a = persistTratamiento("A", paciente1, EstadoTratamiento.EN_CURSO);
        Tratamiento b = persistTratamiento("B", enfermero, paciente2, EstadoTratamiento.EN_CURSO);

        MvcResult r = perform(auth(delete(BASE + "/" + a.getId()), medicoToken), 204);
        assertThat(r.getResponse().getContentAsString()).isEmpty();
        perform(auth(delete(BASE + "/" + b.getId()), enfermeroToken), 204);

        assertThat(tratamientoRepository.count()).isZero();
        perform(auth(get(BASE + "/" + a.getId()), medicoToken), 404);
    }

    @Test
    void deleteComoPacienteDevuelve403() throws Exception {
        Tratamiento t = persistTratamiento("A", paciente1, EstadoTratamiento.EN_CURSO);
        perform(auth(delete(BASE + "/" + t.getId()), paciente1Token), 403);
        assertThat(tratamientoRepository.existsById(t.getId())).isTrue();
    }

    @Test
    void deleteInexistenteDevuelve404() throws Exception {
        for (String token : List.of(medicoToken, enfermeroToken)) {
            MvcResult r = perform(auth(delete(BASE + "/" + MISSING_ID), token), 404);
            assertThat(json(r).get("message").asString()).isEqualTo("No existe el tratamiento con id " + MISSING_ID);
        }
    }
}
