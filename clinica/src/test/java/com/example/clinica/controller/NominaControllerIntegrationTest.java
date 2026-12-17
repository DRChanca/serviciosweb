package com.example.clinica.controller;

import com.example.clinica.model.Enfermero;
import com.example.clinica.model.Medico;
import com.example.clinica.model.Nomina;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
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
class NominaControllerIntegrationTest {

    private static final String BASE = "/clinica/nomina";
    private static final String PASSWORD = "Password123!";
    private static final long INEXISTENTE = 999_999L;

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
    private String medicoToken;
    private Enfermero enfermero;
    private String enfermeroToken;
    private Enfermero otroEnfermero;
    private String otroEnfermeroToken;
    private String pacienteToken;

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

        Usuario uMedico = persistUser("drhouse", Rol.MEDICO);
        medico = medicoRepository.save(new Medico("Dr. House", uMedico, "COL-NOM-1"));
        medicoToken = jwtService.generateToken(uMedico);

        Usuario uEnf = persistUser("sara", Rol.ENFERMERO);
        enfermero = enfermeroRepository.save(new Enfermero("Sara Gil", uEnf));
        enfermeroToken = jwtService.generateToken(uEnf);

        Usuario uOtroEnf = persistUser("tomas", Rol.ENFERMERO);
        otroEnfermero = enfermeroRepository.save(new Enfermero("Tomás Ruiz", uOtroEnf));
        otroEnfermeroToken = jwtService.generateToken(uOtroEnf);

        Usuario uPac = persistUser("ana", Rol.PACIENTE);
        pacienteRepository.save(new Paciente("Ana López", uPac));
        pacienteToken = jwtService.generateToken(uPac);
    }

    // ---------- helpers ----------

    private Usuario persistUser(String username, Rol rol) {
        return usuarioRepository.save(new Usuario(username, passwordEncoder.encode(PASSWORD), rol));
    }

    private Nomina persistNomina(String dinero, Profesional profesional) {
        return nominaRepository.save(new Nomina(new BigDecimal(dinero), profesional));
    }

    private Map<String, Object> body(Object dineroAlMes, Object profesionalId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("dineroAlMes", dineroAlMes);
        body.put("profesionalId", profesionalId);
        return body;
    }

    private MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder builder, String token) {
        return token == null ? builder : builder.header("Authorization", "Bearer " + token);
    }

    private MockHttpServletRequestBuilder withJson(MockHttpServletRequestBuilder builder, Object body) throws Exception {
        return builder.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
    }

    private MvcResult perform(MockHttpServletRequestBuilder builder, String token, int expectedStatus) throws Exception {
        return mockMvc.perform(withToken(builder, token)).andExpect(status().is(expectedStatus)).andReturn();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private List<Long> ids(JsonNode array) {
        assertThat(array.isArray()).isTrue();
        List<Long> ids = new ArrayList<>();
        array.forEach(n -> ids.add(n.get("id").asLong()));
        return ids;
    }

    /** Las seis peticiones del controlador, con cuerpo válido cuando lo requieren. */
    private List<MockHttpServletRequestBuilder> todosLosEndpoints(Long nominaId, Long profesionalId) throws Exception {
        return List.of(
                withJson(post(BASE), body(new BigDecimal("1000.00"), profesionalId)),
                get(BASE),
                get(BASE + "/" + nominaId),
                get(BASE + "/profesional/" + profesionalId),
                withJson(put(BASE + "/" + nominaId), body(new BigDecimal("1100.00"), profesionalId)),
                delete(BASE + "/" + nominaId));
    }

    // ---------- 401 ----------

    @Test
    void sinTokenTodosLosEndpointsDevuelven401() throws Exception {
        Nomina nomina = persistNomina("2000.00", enfermero);
        for (MockHttpServletRequestBuilder req : todosLosEndpoints(nomina.getId(), enfermero.getId())) {
            mockMvc.perform(req)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401));
        }
        assertThat(nominaRepository.count()).isEqualTo(1);
        assertThat(nominaRepository.findById(nomina.getId()).orElseThrow().getDineroAlMes())
                .isEqualByComparingTo("2000.00");
    }

    @Test
    void conTokenInvalidoDevuelve401() throws Exception {
        mockMvc.perform(get(BASE).header("Authorization", "Bearer no.es.valido"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    // ---------- PACIENTE ----------

    @Test
    void pacienteRecibe403EnTodosLosEndpoints() throws Exception {
        Nomina nomina = persistNomina("2000.00", enfermero);
        for (MockHttpServletRequestBuilder req : todosLosEndpoints(nomina.getId(), enfermero.getId())) {
            mockMvc.perform(withToken(req, pacienteToken))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
        }
        assertThat(nominaRepository.count()).isEqualTo(1);
        assertThat(nominaRepository.findById(nomina.getId()).orElseThrow().getDineroAlMes())
                .isEqualByComparingTo("2000.00");
    }

    // ---------- MEDICO ----------

    @Test
    void medicoCreaNominaParaMedicoYParaEnfermero() throws Exception {
        MvcResult rMed = perform(withJson(post(BASE), body(new BigDecimal("3500.50"), medico.getId())),
                medicoToken, 201);
        JsonNode jMed = json(rMed);
        assertThat(jMed.properties()).extracting(Map.Entry::getKey)
                .containsExactly("id", "dineroAlMes", "profesionalId");
        assertThat(jMed.get("id").isNumber()).isTrue();
        assertThat(jMed.get("dineroAlMes").decimalValue()).isEqualByComparingTo("3500.50");
        assertThat(jMed.get("profesionalId").asLong()).isEqualTo(medico.getId());

        MvcResult rEnf = perform(withJson(post(BASE), body(new BigDecimal("1800.00"), enfermero.getId())),
                medicoToken, 201);
        JsonNode jEnf = json(rEnf);
        assertThat(jEnf.get("profesionalId").asLong()).isEqualTo(enfermero.getId());
        assertThat(jEnf.get("dineroAlMes").decimalValue()).isEqualByComparingTo("1800.00");

        assertThat(nominaRepository.count()).isEqualTo(2);
        assertThat(nominaRepository.findByProfesionalId(medico.getId())).hasSize(1);
        assertThat(nominaRepository.findByProfesionalId(enfermero.getId())).hasSize(1);
    }

    @Test
    void medicoPuedeCrearNominaConDineroCero() throws Exception {
        MvcResult r = perform(withJson(post(BASE), body(BigDecimal.ZERO, enfermero.getId())), medicoToken, 201);
        assertThat(json(r).get("dineroAlMes").decimalValue()).isEqualByComparingTo("0");
    }

    @Test
    void medicoListaTodasLasNominas() throws Exception {
        Nomina n1 = persistNomina("3000.00", medico);
        Nomina n2 = persistNomina("1500.00", enfermero);
        Nomina n3 = persistNomina("1600.00", otroEnfermero);

        MvcResult r = perform(get(BASE), medicoToken, 200);
        assertThat(ids(json(r))).containsExactlyInAnyOrder(n1.getId(), n2.getId(), n3.getId());
    }

    @Test
    void medicoListaVaciaSiNoHayNominas() throws Exception {
        MvcResult r = perform(get(BASE), medicoToken, 200);
        assertThat(json(r).isArray()).isTrue();
        assertThat(json(r).size()).isZero();
    }

    @Test
    void medicoLeeCualquierNominaPorId() throws Exception {
        Nomina nEnf = persistNomina("1500.00", enfermero);
        Nomina nMed = persistNomina("3000.00", medico);

        MvcResult r = perform(get(BASE + "/" + nEnf.getId()), medicoToken, 200);
        JsonNode j = json(r);
        assertThat(j.get("id").asLong()).isEqualTo(nEnf.getId());
        assertThat(j.get("dineroAlMes").decimalValue()).isEqualByComparingTo("1500.00");
        assertThat(j.get("profesionalId").asLong()).isEqualTo(enfermero.getId());

        MvcResult r2 = perform(get(BASE + "/" + nMed.getId()), medicoToken, 200);
        assertThat(json(r2).get("profesionalId").asLong()).isEqualTo(medico.getId());
    }

    @Test
    void medicoLeeNominasDeCualquierProfesional() throws Exception {
        Nomina a = persistNomina("1500.00", enfermero);
        Nomina b = persistNomina("1550.00", enfermero);
        persistNomina("1600.00", otroEnfermero);
        Nomina m = persistNomina("3000.00", medico);

        MvcResult r = perform(get(BASE + "/profesional/" + enfermero.getId()), medicoToken, 200);
        JsonNode j = json(r);
        assertThat(ids(j)).containsExactlyInAnyOrder(a.getId(), b.getId());
        j.forEach(n -> assertThat(n.get("profesionalId").asLong()).isEqualTo(enfermero.getId()));

        MvcResult rMed = perform(get(BASE + "/profesional/" + medico.getId()), medicoToken, 200);
        assertThat(ids(json(rMed))).containsExactly(m.getId());
    }

    @Test
    void medicoActualizaNomina() throws Exception {
        Nomina nomina = persistNomina("1500.00", enfermero);

        MvcResult r = perform(withJson(put(BASE + "/" + nomina.getId()),
                body(new BigDecimal("2750.25"), otroEnfermero.getId())), medicoToken, 200);
        JsonNode j = json(r);
        assertThat(j.get("id").asLong()).isEqualTo(nomina.getId());
        assertThat(j.get("dineroAlMes").decimalValue()).isEqualByComparingTo("2750.25");
        assertThat(j.get("profesionalId").asLong()).isEqualTo(otroEnfermero.getId());

        assertThat(nominaRepository.findById(nomina.getId()).orElseThrow().getDineroAlMes())
                .isEqualByComparingTo("2750.25");
        assertThat(nominaRepository.findByProfesionalId(otroEnfermero.getId()))
                .extracting(Nomina::getId).containsExactly(nomina.getId());
        assertThat(nominaRepository.findByProfesionalId(enfermero.getId())).isEmpty();
    }

    @Test
    void medicoBorraNomina() throws Exception {
        Nomina nomina = persistNomina("1500.00", enfermero);
        Nomina otra = persistNomina("1600.00", otroEnfermero);

        MvcResult r = perform(delete(BASE + "/" + nomina.getId()), medicoToken, 204);
        assertThat(r.getResponse().getContentAsString()).isEmpty();
        assertThat(nominaRepository.existsById(nomina.getId())).isFalse();
        assertThat(nominaRepository.existsById(otra.getId())).isTrue();

        perform(get(BASE + "/" + nomina.getId()), medicoToken, 404);
        perform(delete(BASE + "/" + nomina.getId()), medicoToken, 404);
    }

    @Test
    void medicoCrudCompletoEncadenado() throws Exception {
        MvcResult creada = perform(withJson(post(BASE), body(new BigDecimal("1200.00"), enfermero.getId())),
                medicoToken, 201);
        long id = json(creada).get("id").asLong();

        perform(get(BASE + "/" + id), medicoToken, 200);
        assertThat(ids(json(perform(get(BASE), medicoToken, 200)))).containsExactly(id);

        MvcResult actualizada = perform(withJson(put(BASE + "/" + id),
                body(new BigDecimal("1300.00"), enfermero.getId())), medicoToken, 200);
        assertThat(json(actualizada).get("dineroAlMes").decimalValue()).isEqualByComparingTo("1300.00");

        perform(delete(BASE + "/" + id), medicoToken, 204);
        assertThat(json(perform(get(BASE), medicoToken, 200)).size()).isZero();
    }

    // ---------- ENFERMERO ----------

    @Test
    void enfermeroRecibe403EnEscrituras() throws Exception {
        Nomina propia = persistNomina("1500.00", enfermero);

        perform(withJson(post(BASE), body(new BigDecimal("9999.00"), enfermero.getId())), enfermeroToken, 403);
        perform(withJson(put(BASE + "/" + propia.getId()), body(new BigDecimal("9999.00"), enfermero.getId())),
                enfermeroToken, 403);
        perform(delete(BASE + "/" + propia.getId()), enfermeroToken, 403);

        assertThat(nominaRepository.count()).isEqualTo(1);
        assertThat(nominaRepository.findById(propia.getId()).orElseThrow().getDineroAlMes())
                .isEqualByComparingTo("1500.00");
    }

    @Test
    void enfermeroListaSoloSusPropiasNominas() throws Exception {
        Nomina a = persistNomina("1500.00", enfermero);
        Nomina b = persistNomina("1550.00", enfermero);
        Nomina ajena = persistNomina("1600.00", otroEnfermero);
        persistNomina("3000.00", medico);

        JsonNode j = json(perform(get(BASE), enfermeroToken, 200));
        assertThat(ids(j)).containsExactlyInAnyOrder(a.getId(), b.getId());
        j.forEach(n -> assertThat(n.get("profesionalId").asLong()).isEqualTo(enfermero.getId()));

        JsonNode jOtro = json(perform(get(BASE), otroEnfermeroToken, 200));
        assertThat(ids(jOtro)).containsExactly(ajena.getId());
    }

    @Test
    void enfermeroSinNominasRecibeListaVacia() throws Exception {
        persistNomina("1600.00", otroEnfermero);
        JsonNode j = json(perform(get(BASE), enfermeroToken, 200));
        assertThat(j.isArray()).isTrue();
        assertThat(j.size()).isZero();
    }

    @Test
    void enfermeroSinPerfilProfesionalRecibe404EnListado() throws Exception {
        String token = jwtService.generateToken(persistUser("huerfano", Rol.ENFERMERO));
        MvcResult r = perform(get(BASE), token, 404);
        assertThat(json(r).get("message").asString())
                .isEqualTo("No existe un perfil de profesional asociado al usuario autenticado");
    }

    @Test
    void enfermeroLeeSuNominaPorIdPeroNoLaAjenaNiInexistente() throws Exception {
        Nomina propia = persistNomina("1500.00", enfermero);
        Nomina ajena = persistNomina("1600.00", otroEnfermero);
        Nomina deMedico = persistNomina("3000.00", medico);

        JsonNode j = json(perform(get(BASE + "/" + propia.getId()), enfermeroToken, 200));
        assertThat(j.get("id").asLong()).isEqualTo(propia.getId());
        assertThat(j.get("profesionalId").asLong()).isEqualTo(enfermero.getId());

        perform(get(BASE + "/" + ajena.getId()), enfermeroToken, 403);
        perform(get(BASE + "/" + deMedico.getId()), enfermeroToken, 403);
        perform(get(BASE + "/" + INEXISTENTE), enfermeroToken, 403);
    }

    @Test
    void enfermeroLeeNominasDeSuProfesionalPeroNoDeOtro() throws Exception {
        Nomina propia = persistNomina("1500.00", enfermero);
        persistNomina("1600.00", otroEnfermero);

        JsonNode j = json(perform(get(BASE + "/profesional/" + enfermero.getId()), enfermeroToken, 200));
        assertThat(ids(j)).containsExactly(propia.getId());

        perform(get(BASE + "/profesional/" + otroEnfermero.getId()), enfermeroToken, 403);
        perform(get(BASE + "/profesional/" + medico.getId()), enfermeroToken, 403);
        perform(get(BASE + "/profesional/" + INEXISTENTE), enfermeroToken, 403);
    }

    // ---------- 400 ----------

    @Test
    void crearConDineroNegativoDevuelve400() throws Exception {
        MvcResult r = perform(withJson(post(BASE), body(new BigDecimal("-0.01"), enfermero.getId())),
                medicoToken, 400);
        assertThat(json(r).get("fieldErrors").get("dineroAlMes").asString())
                .isEqualTo("El dinero al mes no puede ser negativo");
        assertThat(nominaRepository.count()).isZero();
    }

    @Test
    void crearConCamposNulosDevuelve400() throws Exception {
        MvcResult r = perform(withJson(post(BASE), body(null, null)), medicoToken, 400);
        JsonNode fieldErrors = json(r).get("fieldErrors");
        assertThat(fieldErrors.get("dineroAlMes").asString()).isEqualTo("El dinero al mes es obligatorio");
        assertThat(fieldErrors.get("profesionalId").asString()).isEqualTo("El profesionalId es obligatorio");

        MvcResult sinDinero = perform(withJson(post(BASE), body(null, enfermero.getId())), medicoToken, 400);
        assertThat(json(sinDinero).get("fieldErrors").has("dineroAlMes")).isTrue();
        assertThat(json(sinDinero).get("fieldErrors").has("profesionalId")).isFalse();

        MvcResult sinProf = perform(withJson(post(BASE), body(new BigDecimal("100.00"), null)), medicoToken, 400);
        assertThat(json(sinProf).get("fieldErrors").has("profesionalId")).isTrue();
        assertThat(json(sinProf).get("fieldErrors").has("dineroAlMes")).isFalse();

        assertThat(nominaRepository.count()).isZero();
    }

    @Test
    void actualizarConDatosInvalidosDevuelve400() throws Exception {
        Nomina nomina = persistNomina("1500.00", enfermero);

        MvcResult neg = perform(withJson(put(BASE + "/" + nomina.getId()),
                body(new BigDecimal("-5"), enfermero.getId())), medicoToken, 400);
        assertThat(json(neg).get("fieldErrors").has("dineroAlMes")).isTrue();

        MvcResult nulos = perform(withJson(put(BASE + "/" + nomina.getId()), body(null, null)), medicoToken, 400);
        assertThat(json(nulos).get("fieldErrors").has("dineroAlMes")).isTrue();
        assertThat(json(nulos).get("fieldErrors").has("profesionalId")).isTrue();

        assertThat(nominaRepository.findById(nomina.getId()).orElseThrow().getDineroAlMes())
                .isEqualByComparingTo("1500.00");
    }

    @Test
    void cuerpoMalFormadoOIdNoNumericoDevuelve400() throws Exception {
        mockMvc.perform(post(BASE).header("Authorization", "Bearer " + medicoToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{malformado"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        perform(get(BASE + "/abc"), medicoToken, 400);
    }

    // ---------- 404 ----------

    @Test
    void medicoRecibe404ConNominaInexistente() throws Exception {
        perform(get(BASE + "/" + INEXISTENTE), medicoToken, 404);
        perform(withJson(put(BASE + "/" + INEXISTENTE), body(new BigDecimal("100.00"), enfermero.getId())),
                medicoToken, 404);
        MvcResult r = perform(delete(BASE + "/" + INEXISTENTE), medicoToken, 404);
        assertThat(json(r).get("message").asString()).isEqualTo("No existe la nómina con id " + INEXISTENTE);
    }

    @Test
    void medicoRecibe404ConProfesionalInexistente() throws Exception {
        MvcResult r = perform(withJson(post(BASE), body(new BigDecimal("100.00"), INEXISTENTE)), medicoToken, 404);
        assertThat(json(r).get("message").asString()).isEqualTo("No existe el profesional con id " + INEXISTENTE);
        assertThat(nominaRepository.count()).isZero();

        Nomina nomina = persistNomina("1500.00", enfermero);
        perform(withJson(put(BASE + "/" + nomina.getId()), body(new BigDecimal("100.00"), INEXISTENTE)),
                medicoToken, 404);
        assertThat(nominaRepository.findById(nomina.getId()).orElseThrow().getDineroAlMes())
                .isEqualByComparingTo("1500.00");
    }

    @Test
    void medicoConsultaNominasDeProfesionalInexistenteRecibeListaVacia() throws Exception {
        // NominaService.findByProfesionalId no valida la existencia del profesional
        JsonNode j = json(perform(get(BASE + "/profesional/" + INEXISTENTE), medicoToken, 200));
        assertThat(j.isArray()).isTrue();
        assertThat(j.size()).isZero();
    }
}
