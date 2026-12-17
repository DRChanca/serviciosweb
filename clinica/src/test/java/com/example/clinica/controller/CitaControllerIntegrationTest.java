package com.example.clinica.controller;

import com.example.clinica.model.Cita;
import com.example.clinica.model.Enfermero;
import com.example.clinica.model.Medico;
import com.example.clinica.model.Paciente;
import com.example.clinica.model.Profesional;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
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
class CitaControllerIntegrationTest {

    private static final String BASE = "/clinica/cita";
    private static final LocalDateTime F1 = LocalDateTime.of(2027, 1, 10, 9, 30, 15);
    private static final LocalDateTime F2 = LocalDateTime.of(2027, 1, 12, 11, 0, 45);
    private static final LocalDateTime F3 = LocalDateTime.of(2027, 2, 1, 16, 15, 5);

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
    @Autowired private JwtService jwtService;

    private Medico medico;
    private Enfermero enfermero;
    private Paciente pacienteA;
    private Paciente pacienteB;
    private String tokenMedico;
    private String tokenEnfermero;
    private String tokenPacienteA;
    private String tokenPacienteB;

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
        tokenMedico = jwtService.generateToken(uMedico);

        Usuario uEnfermero = persistUser("enfermero", Rol.ENFERMERO);
        enfermero = enfermeroRepository.save(new Enfermero("Enf. Carla", uEnfermero));
        tokenEnfermero = jwtService.generateToken(uEnfermero);

        Usuario uPacA = persistUser("pacientea", Rol.PACIENTE);
        pacienteA = pacienteRepository.save(new Paciente("Paciente A", uPacA));
        tokenPacienteA = jwtService.generateToken(uPacA);

        Usuario uPacB = persistUser("pacienteb", Rol.PACIENTE);
        pacienteB = pacienteRepository.save(new Paciente("Paciente B", uPacB));
        tokenPacienteB = jwtService.generateToken(uPacB);
    }

    // ---------- helpers ----------

    private Usuario persistUser(String username, Rol rol) {
        return usuarioRepository.save(new Usuario(username, "{noop}irrelevante", rol));
    }

    private Cita persistCita(Profesional profesional, Paciente paciente, LocalDateTime fecha) {
        return citaRepository.save(new Cita(profesional, paciente, fecha));
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header("Authorization", "Bearer " + token);
    }

    private MockHttpServletRequestBuilder withJson(MockHttpServletRequestBuilder builder, Object body) throws Exception {
        return builder.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
    }

    private static Map<String, Object> createBody(Long profesionalId, LocalDateTime fecha) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("profesionalId", profesionalId);
        body.put("fecha", fecha == null ? null : fecha.toString());
        return body;
    }

    private static Map<String, Object> updateBody(Long profesionalId, Long pacienteId, LocalDateTime fecha) {
        Map<String, Object> body = createBody(profesionalId, fecha);
        body.put("pacienteId", pacienteId);
        return body;
    }

    private MvcResult perform(MockHttpServletRequestBuilder builder, int expectedStatus) throws Exception {
        return mockMvc.perform(builder).andExpect(status().is(expectedStatus)).andReturn();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static List<Long> ids(JsonNode array) {
        List<Long> ids = new ArrayList<>();
        array.forEach(n -> ids.add(n.get("id").asLong()));
        return ids;
    }

    private static void assertCita(JsonNode node, Long id, Long profesionalId, Long pacienteId, LocalDateTime fecha) {
        if (id != null) {
            assertThat(node.get("id").asLong()).isEqualTo(id);
        } else {
            assertThat(node.get("id").isNumber()).isTrue();
        }
        assertThat(node.get("profesionalId").asLong()).isEqualTo(profesionalId);
        assertThat(node.get("pacienteId").asLong()).isEqualTo(pacienteId);
        assertThat(LocalDateTime.parse(node.get("fecha").asString())).isEqualTo(fecha);
    }

    // ---------- 401 sin token ----------

    @Test
    void todosLosEndpointsSinTokenDevuelven401() throws Exception {
        Cita cita = persistCita(medico, pacienteA, F1);
        Long id = cita.getId();
        List<MockHttpServletRequestBuilder> requests = List.of(
                withJson(post(BASE), createBody(medico.getId(), F1)),
                get(BASE),
                get(BASE + "/" + id),
                get(BASE + "/paciente/" + pacienteA.getId()),
                get(BASE + "/profesional/" + medico.getId()),
                withJson(put(BASE + "/" + id), updateBody(medico.getId(), pacienteA.getId(), F2)),
                delete(BASE + "/" + id));
        for (MockHttpServletRequestBuilder request : requests) {
            mockMvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401));
        }
        assertThat(citaRepository.count()).isEqualTo(1);
        assertThat(citaRepository.findById(id).orElseThrow().getFecha()).isEqualTo(F1);
    }

    // ---------- POST ----------

    @Test
    void pacienteCreaCitaConMedicoYConEnfermeroUsandoSuPacienteIdDelJwt() throws Exception {
        MvcResult conMedico = perform(auth(withJson(post(BASE), createBody(medico.getId(), F1)), tokenPacienteA), 201);
        assertCita(json(conMedico), null, medico.getId(), pacienteA.getId(), F1);

        MvcResult conEnfermero = perform(auth(withJson(post(BASE), createBody(enfermero.getId(), F2)), tokenPacienteA), 201);
        assertCita(json(conEnfermero), null, enfermero.getId(), pacienteA.getId(), F2);

        assertThat(citaRepository.count()).isEqualTo(2);
        assertThat(citaRepository.findByPacienteIdOrderByFechaAsc(pacienteA.getId())).hasSize(2);
        assertThat(citaRepository.findByPacienteIdOrderByFechaAsc(pacienteB.getId())).isEmpty();
    }

    @Test
    void postIgnoraPacienteIdEnviadoEnElBody() throws Exception {
        Map<String, Object> body = createBody(medico.getId(), F1);
        body.put("pacienteId", pacienteB.getId());
        MvcResult r = perform(auth(withJson(post(BASE), body), tokenPacienteA), 201);
        assertCita(json(r), null, medico.getId(), pacienteA.getId(), F1);
        assertThat(citaRepository.findByPacienteIdOrderByFechaAsc(pacienteB.getId())).isEmpty();
    }

    @Test
    void postComoMedicoOEnfermeroDevuelve403() throws Exception {
        for (String token : List.of(tokenMedico, tokenEnfermero)) {
            mockMvc.perform(auth(withJson(post(BASE), createBody(medico.getId(), F1)), token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
        }
        assertThat(citaRepository.count()).isZero();
    }

    @Test
    void postPacienteSinPerfilDevuelve404() throws Exception {
        String token = jwtService.generateToken(persistUser("sinperfil", Rol.PACIENTE));
        mockMvc.perform(auth(withJson(post(BASE), createBody(medico.getId(), F1)), token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No existe un perfil de paciente asociado al usuario autenticado"));
        assertThat(citaRepository.count()).isZero();
    }

    @Test
    void postConProfesionalInexistenteDevuelve404() throws Exception {
        long inexistente = medico.getId() + enfermero.getId() + 1000;
        mockMvc.perform(auth(withJson(post(BASE), createBody(inexistente, F1)), tokenPacienteA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No existe el profesional con id " + inexistente));
        assertThat(citaRepository.count()).isZero();
    }

    @Test
    void postSinCamposObligatoriosDevuelve400() throws Exception {
        MvcResult r = perform(auth(withJson(post(BASE), createBody(null, null)), tokenPacienteA), 400);
        JsonNode fieldErrors = json(r).get("fieldErrors");
        assertThat(fieldErrors.get("profesionalId").asString()).isEqualTo("El profesionalId es obligatorio");
        assertThat(fieldErrors.get("fecha").asString()).isEqualTo("La fecha de la cita es obligatoria");
        assertThat(citaRepository.count()).isZero();
    }

    @Test
    void postConFechaMalFormadaDevuelve400() throws Exception {
        Map<String, Object> body = createBody(medico.getId(), null);
        body.put("fecha", "no-es-una-fecha");
        perform(auth(withJson(post(BASE), body), tokenPacienteA), 400);
        assertThat(citaRepository.count()).isZero();
    }

    // ---------- GET / ----------

    @Test
    void getAllComoPacienteSoloDevuelveSusCitasOrdenadasPorFecha() throws Exception {
        Cita a3 = persistCita(medico, pacienteA, F3);
        Cita a1 = persistCita(enfermero, pacienteA, F1);
        persistCita(medico, pacienteB, F2);
        Cita a2 = persistCita(medico, pacienteA, F2);

        MvcResult r = perform(auth(get(BASE), tokenPacienteA), 200);
        JsonNode array = json(r);
        assertThat(ids(array)).containsExactly(a1.getId(), a2.getId(), a3.getId());
        assertCita(array.get(0), a1.getId(), enfermero.getId(), pacienteA.getId(), F1);
    }

    @Test
    void getAllComoMedicoYEnfermeroDevuelveTodas() throws Exception {
        Cita c1 = persistCita(medico, pacienteA, F1);
        Cita c2 = persistCita(enfermero, pacienteB, F2);
        Cita c3 = persistCita(medico, pacienteB, F3);

        for (String token : List.of(tokenMedico, tokenEnfermero)) {
            MvcResult r = perform(auth(get(BASE), token), 200);
            assertThat(ids(json(r))).containsExactlyInAnyOrder(c1.getId(), c2.getId(), c3.getId());
        }
    }

    @Test
    void getAllComoPacienteSinPerfilDevuelve404() throws Exception {
        String token = jwtService.generateToken(persistUser("sinperfil", Rol.PACIENTE));
        perform(auth(get(BASE), token), 404);
    }

    // ---------- GET /{id} ----------

    @Test
    void getByIdComoMedicoYEnfermeroDevuelveCualquierCita() throws Exception {
        Cita cita = persistCita(enfermero, pacienteB, F2);
        for (String token : List.of(tokenMedico, tokenEnfermero)) {
            MvcResult r = perform(auth(get(BASE + "/" + cita.getId()), token), 200);
            assertCita(json(r), cita.getId(), enfermero.getId(), pacienteB.getId(), F2);
        }
    }

    @Test
    void getByIdComoPacienteDevuelve200EnLaSuyaY403EnAjena() throws Exception {
        Cita propia = persistCita(medico, pacienteA, F1);
        Cita ajena = persistCita(medico, pacienteB, F2);

        MvcResult r = perform(auth(get(BASE + "/" + propia.getId()), tokenPacienteA), 200);
        assertCita(json(r), propia.getId(), medico.getId(), pacienteA.getId(), F1);

        mockMvc.perform(auth(get(BASE + "/" + ajena.getId()), tokenPacienteA))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void getByIdInexistenteDevuelve404ParaProfesionalY403ParaPaciente() throws Exception {
        perform(auth(get(BASE + "/999999"), tokenMedico), 404);
        perform(auth(get(BASE + "/999999"), tokenPacienteA), 403);
    }

    // ---------- GET /paciente/{pacienteId} ----------

    @Test
    void getByPacienteComoMedicoYEnfermeroDevuelveCitasOrdenadas() throws Exception {
        Cita b2 = persistCita(medico, pacienteB, F2);
        Cita b1 = persistCita(enfermero, pacienteB, F1);
        persistCita(medico, pacienteA, F3);

        for (String token : List.of(tokenMedico, tokenEnfermero)) {
            MvcResult r = perform(auth(get(BASE + "/paciente/" + pacienteB.getId()), token), 200);
            assertThat(ids(json(r))).containsExactly(b1.getId(), b2.getId());
        }
    }

    @Test
    void getByPacienteComoPacienteDevuelve200EnLasSuyasY403EnAjenas() throws Exception {
        Cita a1 = persistCita(medico, pacienteA, F1);
        persistCita(medico, pacienteB, F2);

        MvcResult r = perform(auth(get(BASE + "/paciente/" + pacienteA.getId()), tokenPacienteA), 200);
        assertThat(ids(json(r))).containsExactly(a1.getId());

        perform(auth(get(BASE + "/paciente/" + pacienteB.getId()), tokenPacienteA), 403);
        perform(auth(get(BASE + "/paciente/" + pacienteA.getId()), tokenPacienteB), 403);
    }

    // ---------- GET /profesional/{profesionalId} ----------

    @Test
    void getByProfesionalSinRangoDevuelveSusCitasOrdenadas() throws Exception {
        Cita m3 = persistCita(medico, pacienteA, F3);
        Cita m1 = persistCita(medico, pacienteB, F1);
        persistCita(enfermero, pacienteA, F2);

        for (String token : List.of(tokenMedico, tokenEnfermero)) {
            MvcResult r = perform(auth(get(BASE + "/profesional/" + medico.getId()), token), 200);
            assertThat(ids(json(r))).containsExactly(m1.getId(), m3.getId());
        }
    }

    @Test
    void getByProfesionalConRangoFiltraPorFecha() throws Exception {
        Cita m1 = persistCita(medico, pacienteA, F1);
        Cita m2 = persistCita(medico, pacienteB, F2);
        persistCita(medico, pacienteA, F3);
        persistCita(enfermero, pacienteA, F2);

        for (String token : List.of(tokenMedico, tokenEnfermero)) {
            MvcResult r = perform(auth(get(BASE + "/profesional/" + medico.getId())
                    .param("desde", "2027-01-01T00:00:00")
                    .param("hasta", "2027-01-31T23:59:59"), token), 200);
            JsonNode array = json(r);
            assertThat(ids(array)).containsExactly(m1.getId(), m2.getId());
            assertCita(array.get(1), m2.getId(), medico.getId(), pacienteB.getId(), F2);
        }

        MvcResult enfermeroRange = perform(auth(get(BASE + "/profesional/" + enfermero.getId())
                .param("desde", "2027-02-01T00:00:00")
                .param("hasta", "2027-02-28T00:00:00"), tokenMedico), 200);
        assertThat(ids(json(enfermeroRange))).isEmpty();
    }

    @Test
    void getByProfesionalComoPacienteDevuelve403() throws Exception {
        persistCita(medico, pacienteA, F1);
        perform(auth(get(BASE + "/profesional/" + medico.getId()), tokenPacienteA), 403);
        perform(auth(get(BASE + "/profesional/" + medico.getId())
                .param("desde", "2027-01-01T00:00:00")
                .param("hasta", "2027-01-31T00:00:00"), tokenPacienteA), 403);
    }

    @Test
    void getByProfesionalConSoloUnoDeLosParametrosDevuelve400() throws Exception {
        MvcResult soloDesde = perform(auth(get(BASE + "/profesional/" + medico.getId())
                .param("desde", "2027-01-01T00:00:00"), tokenMedico), 400);
        assertThat(json(soloDesde).get("message").asString())
                .isEqualTo("Los parámetros 'desde' y 'hasta' deben indicarse juntos");

        MvcResult soloHasta = perform(auth(get(BASE + "/profesional/" + medico.getId())
                .param("hasta", "2027-01-31T00:00:00"), tokenEnfermero), 400);
        assertThat(json(soloHasta).get("message").asString())
                .isEqualTo("Los parámetros 'desde' y 'hasta' deben indicarse juntos");
    }

    @Test
    void getByProfesionalConHastaAnteriorADesdeDevuelve400() throws Exception {
        MvcResult r = perform(auth(get(BASE + "/profesional/" + medico.getId())
                .param("desde", "2027-02-01T00:00:00")
                .param("hasta", "2027-01-01T00:00:00"), tokenMedico), 400);
        assertThat(json(r).get("message").asString()).isEqualTo("La fecha 'hasta' no puede ser anterior a 'desde'");
    }

    @Test
    void getByProfesionalConFechaMalFormadaDevuelve400() throws Exception {
        perform(auth(get(BASE + "/profesional/" + medico.getId())
                .param("desde", "ayer")
                .param("hasta", "2027-01-01T00:00:00"), tokenMedico), 400);
    }

    // ---------- PUT ----------

    @Test
    void putComoMedicoYEnfermeroActualizaCualquierCita() throws Exception {
        Cita cita = persistCita(medico, pacienteA, F1);

        MvcResult r1 = perform(auth(withJson(put(BASE + "/" + cita.getId()),
                updateBody(enfermero.getId(), pacienteB.getId(), F2)), tokenMedico), 200);
        assertCita(json(r1), cita.getId(), enfermero.getId(), pacienteB.getId(), F2);

        MvcResult r2 = perform(auth(withJson(put(BASE + "/" + cita.getId()),
                updateBody(medico.getId(), pacienteA.getId(), F3)), tokenEnfermero), 200);
        assertCita(json(r2), cita.getId(), medico.getId(), pacienteA.getId(), F3);

        Cita stored = citaRepository.findById(cita.getId()).orElseThrow();
        assertThat(stored.getFecha()).isEqualTo(F3);
        assertThat(citaRepository.findByPacienteIdOrderByFechaAsc(pacienteA.getId()))
                .extracting(Cita::getId).containsExactly(cita.getId());
    }

    @Test
    void putComoPacienteOwnerActualizaManteniendoSuPacienteIdDelJwt() throws Exception {
        Cita cita = persistCita(medico, pacienteA, F1);

        MvcResult r = perform(auth(withJson(put(BASE + "/" + cita.getId()),
                updateBody(enfermero.getId(), pacienteB.getId(), F2)), tokenPacienteA), 200);
        assertCita(json(r), cita.getId(), enfermero.getId(), pacienteA.getId(), F2);

        assertThat(citaRepository.findByPacienteIdOrderByFechaAsc(pacienteA.getId()))
                .extracting(Cita::getId).containsExactly(cita.getId());
        assertThat(citaRepository.findByPacienteIdOrderByFechaAsc(pacienteB.getId())).isEmpty();
    }

    @Test
    void putComoPacienteOwnerSinPacienteIdEnBodyActualiza() throws Exception {
        Cita cita = persistCita(medico, pacienteA, F1);
        MvcResult r = perform(auth(withJson(put(BASE + "/" + cita.getId()),
                createBody(medico.getId(), F3)), tokenPacienteA), 200);
        assertCita(json(r), cita.getId(), medico.getId(), pacienteA.getId(), F3);
    }

    @Test
    void putComoPacienteSobreCitaAjenaDevuelve403() throws Exception {
        Cita ajena = persistCita(medico, pacienteB, F1);
        mockMvc.perform(auth(withJson(put(BASE + "/" + ajena.getId()),
                        updateBody(medico.getId(), pacienteA.getId(), F2)), tokenPacienteA))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        Cita stored = citaRepository.findById(ajena.getId()).orElseThrow();
        assertThat(stored.getFecha()).isEqualTo(F1);
        assertThat(citaRepository.findByPacienteIdOrderByFechaAsc(pacienteB.getId()))
                .extracting(Cita::getId).containsExactly(ajena.getId());
    }

    @Test
    void putComoMedicoSinPacienteIdDevuelve400() throws Exception {
        Cita cita = persistCita(medico, pacienteA, F1);
        MvcResult r = perform(auth(withJson(put(BASE + "/" + cita.getId()),
                updateBody(medico.getId(), null, F2)), tokenMedico), 400);
        assertThat(json(r).get("message").asString()).isEqualTo("El pacienteId es obligatorio");
        assertThat(citaRepository.findById(cita.getId()).orElseThrow().getFecha()).isEqualTo(F1);
    }

    @Test
    void putSinCamposObligatoriosDevuelve400() throws Exception {
        Cita cita = persistCita(medico, pacienteA, F1);
        MvcResult r = perform(auth(withJson(put(BASE + "/" + cita.getId()),
                updateBody(null, pacienteA.getId(), null)), tokenMedico), 400);
        JsonNode fieldErrors = json(r).get("fieldErrors");
        assertThat(fieldErrors.has("profesionalId")).isTrue();
        assertThat(fieldErrors.has("fecha")).isTrue();
    }

    @Test
    void putConCitaOProfesionalOPacienteInexistenteDevuelve404() throws Exception {
        Cita cita = persistCita(medico, pacienteA, F1);
        perform(auth(withJson(put(BASE + "/999999"),
                updateBody(medico.getId(), pacienteA.getId(), F2)), tokenMedico), 404);
        perform(auth(withJson(put(BASE + "/" + cita.getId()),
                updateBody(999999L, pacienteA.getId(), F2)), tokenMedico), 404);
        perform(auth(withJson(put(BASE + "/" + cita.getId()),
                updateBody(medico.getId(), 999999L, F2)), tokenEnfermero), 404);
        assertThat(citaRepository.findById(cita.getId()).orElseThrow().getFecha()).isEqualTo(F1);
    }

    // ---------- DELETE ----------

    @Test
    void deleteComoMedicoYEnfermeroBorraCualquierCita() throws Exception {
        Cita c1 = persistCita(medico, pacienteA, F1);
        Cita c2 = persistCita(enfermero, pacienteB, F2);

        perform(auth(delete(BASE + "/" + c1.getId()), tokenMedico), 204);
        perform(auth(delete(BASE + "/" + c2.getId()), tokenEnfermero), 204);
        assertThat(citaRepository.count()).isZero();
    }

    @Test
    void deleteComoPacienteOwnerBorraSuCita() throws Exception {
        Cita propia = persistCita(medico, pacienteA, F1);
        Cita otra = persistCita(medico, pacienteB, F2);

        perform(auth(delete(BASE + "/" + propia.getId()), tokenPacienteA), 204);
        assertThat(citaRepository.existsById(propia.getId())).isFalse();
        assertThat(citaRepository.existsById(otra.getId())).isTrue();
    }

    @Test
    void deleteComoPacienteSobreCitaAjenaDevuelve403() throws Exception {
        Cita ajena = persistCita(medico, pacienteB, F1);
        mockMvc.perform(auth(delete(BASE + "/" + ajena.getId()), tokenPacienteA))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        assertThat(citaRepository.existsById(ajena.getId())).isTrue();
    }

    @Test
    void deleteInexistenteDevuelve404ParaProfesionalY403ParaPaciente() throws Exception {
        perform(auth(delete(BASE + "/999999"), tokenMedico), 404);
        perform(auth(delete(BASE + "/999999"), tokenPacienteA), 403);
    }
}
