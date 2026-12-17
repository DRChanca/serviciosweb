package com.example.garaje.controller;

import com.example.garaje.model.Estancia;
import com.example.garaje.model.MatriculaRegistrada;
import com.example.garaje.repository.EstanciaRepository;
import com.example.garaje.repository.MatriculaRegistradaRepository;
import com.example.garaje.security.ApiKeyAuthenticationFilter;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class EstanciaControllerIntegrationTest {

    private static final String BASE = "/parking/estancia";
    private static final String AUTH = "Authorization";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private MatriculaRegistradaRepository matriculaRegistradaRepository;
    @Autowired private EstanciaRepository estanciaRepository;

    @Value("${app.jwt.secret}") private String jwtSecret;
    @Value("${app.jwt.issuer}") private String jwtIssuer;
    @Value("${app.api-key.value}") private String apiKey;

    @BeforeEach
    void cleanDb() {
        estanciaRepository.deleteAllInBatch();
        matriculaRegistradaRepository.deleteAllInBatch();
    }

    // ---------- helpers ----------

    private String tokenFor(String username, Long uid, String role) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .issuer(jwtIssuer)
                .subject(username)
                .claim("uid", uid)
                .claim("role", role)
                .issuedAt(new Date(now))
                .expiration(new Date(now + 3_600_000L))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();
    }

    private String bearerMedico() {
        return "Bearer " + tokenFor("drmartin", 1L, "MEDICO");
    }

    private String bearerEnfermero() {
        return "Bearer " + tokenFor("enflucia", 2L, "ENFERMERO");
    }

    private String bearerPaciente() {
        return "Bearer " + tokenFor("ana", 3L, "PACIENTE");
    }

    private Map<String, Object> body(String matricula, LocalDateTime llegada, LocalDateTime salida) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("matricula", matricula);
        map.put("horaLlegada", llegada == null ? null : llegada.toString());
        map.put("horaSalida", salida == null ? null : salida.toString());
        return map;
    }

    private String json(Object value) {
        return objectMapper.writeValueAsString(value);
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private MatriculaRegistrada registrar(String matricula, Long profesionalId) {
        return matriculaRegistradaRepository.saveAndFlush(new MatriculaRegistrada(matricula, profesionalId));
    }

    private Estancia estancia(String matricula, LocalDateTime llegada, LocalDateTime salida) {
        return estanciaRepository.saveAndFlush(new Estancia(matricula, llegada, salida));
    }

    private static LocalDateTime haceHoras(long horas) {
        return LocalDateTime.now().minusHours(horas).truncatedTo(ChronoUnit.SECONDS);
    }

    // ---------- Seguridad ----------

    @Test
    void sinCredencialesDevuelve401() throws Exception {
        mockMvc.perform(get(BASE))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value(BASE));

        mockMvc.perform(get(BASE + "/dentro"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post(BASE + "/sale").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("matricula", "1234ABC"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void jwtManipuladoOExpiradoYApiKeyInvalidaDevuelven401() throws Exception {
        String token = tokenFor("drmartin", 1L, "MEDICO");
        String[] parts = token.split("\\.");
        char first = parts[2].charAt(0);
        String tampered = parts[0] + "." + parts[1] + "." + (first == 'A' ? 'B' : 'A') + parts[2].substring(1);

        mockMvc.perform(get(BASE).header(AUTH, "Bearer " + tampered))
                .andExpect(status().isUnauthorized());

        String expired = Jwts.builder()
                .issuer(jwtIssuer).subject("drmartin").claim("uid", 1L).claim("role", "MEDICO")
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();

        mockMvc.perform(get(BASE + "/dentro").header(AUTH, "Bearer " + expired))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get(BASE).header(ApiKeyAuthenticationFilter.API_KEY_HEADER, "clave-incorrecta"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void jwtConRolPacienteDevuelve403() throws Exception {
        mockMvc.perform(get(BASE).header(AUTH, bearerPaciente()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.path").value(BASE));

        mockMvc.perform(post(BASE).header(AUTH, bearerPaciente())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("1234ABC", null, null))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(BASE + "/historial/1").header(AUTH, bearerPaciente()))
                .andExpect(status().isForbidden());
    }

    @Test
    void accesoValidoConJwtMedicoEnfermeroYApiKey() throws Exception {
        mockMvc.perform(get(BASE).header(AUTH, bearerMedico()))
                .andExpect(status().isOk());

        mockMvc.perform(get(BASE + "/dentro").header(AUTH, bearerEnfermero()))
                .andExpect(status().isOk());

        mockMvc.perform(get(BASE + "/historial/1").header(ApiKeyAuthenticationFilter.API_KEY_HEADER, apiKey))
                .andExpect(status().isOk());
    }

    // ---------- POST /parking/estancia ----------

    @Test
    void createSoloConMatriculaRegistraEntradaAhora() throws Exception {
        registrar("1234ABC", 1L);
        LocalDateTime antes = LocalDateTime.now().minusSeconds(1);

        MvcResult result = mockMvc.perform(post(BASE)
                        .header(AUTH, bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("matricula", "  1234abc "))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.matricula").value("1234ABC"))
                .andExpect(jsonPath("$.horaSalida").value(nullValue()))
                .andReturn();

        LocalDateTime llegada = LocalDateTime.parse(json(result).get("horaLlegada").asString());
        assertThat(llegada).isAfterOrEqualTo(antes).isBeforeOrEqualTo(LocalDateTime.now().plusSeconds(1));

        Estancia stored = estanciaRepository.findById(json(result).get("id").asLong()).orElseThrow();
        assertThat(stored.getHoraSalida()).isNull();
        assertThat(stored.getMatricula()).isEqualTo("1234ABC");
    }

    @Test
    void createConMatriculaNoAutorizadaDevuelve403() throws Exception {
        mockMvc.perform(post(BASE)
                        .header(AUTH, bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("9999ZZZ", null, null))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        assertThat(estanciaRepository.count()).isZero();
    }

    @Test
    void createConCocheYaDentroDevuelve409() throws Exception {
        registrar("1234ABC", 1L);
        estancia("1234ABC", haceHoras(2), null);

        mockMvc.perform(post(BASE)
                        .header(ApiKeyAuthenticationFilter.API_KEY_HEADER, apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("1234abc", null, null))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        assertThat(estanciaRepository.count()).isEqualTo(1);
    }

    @Test
    void createHistoricoNoRequiereAutorizacionNiImpideAbierta() throws Exception {
        // Matrícula no registrada y con una estancia abierta: el histórico cerrado se admite igualmente
        estancia("5555EEE", haceHoras(1), null);
        LocalDateTime llegada = LocalDateTime.of(2026, 1, 10, 8, 0);
        LocalDateTime salida = LocalDateTime.of(2026, 1, 10, 17, 30);

        mockMvc.perform(post(BASE)
                        .header(AUTH, bearerEnfermero())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("5555eee", llegada, salida))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.matricula").value("5555EEE"))
                .andExpect(jsonPath("$.horaLlegada").value("2026-01-10T08:00:00"))
                .andExpect(jsonPath("$.horaSalida").value("2026-01-10T17:30:00"));

        assertThat(estanciaRepository.count()).isEqualTo(2);
    }

    @Test
    void createConSalidaAnteriorAEntradaODatosInvalidosDevuelve400() throws Exception {
        registrar("1234ABC", 1L);

        mockMvc.perform(post(BASE)
                        .header(AUTH, bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("1234ABC", LocalDateTime.of(2026, 1, 10, 10, 0),
                                LocalDateTime.of(2026, 1, 10, 9, 0)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(post(BASE)
                        .header(AUTH, bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("   ", null, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.matricula").exists());

        mockMvc.perform(post(BASE)
                        .header(AUTH, bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("A".repeat(21), null, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.matricula").exists());

        mockMvc.perform(post(BASE)
                        .header(AUTH, bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matricula\":\"1234ABC\",\"horaLlegada\":\"no-es-fecha\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post(BASE)
                        .header(AUTH, bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{malformado"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        assertThat(estanciaRepository.count()).isZero();
    }

    // ---------- GET /parking/estancia, GET /parking/estancia/{id} ----------

    @Test
    void findAllYFindByIdFuncionanYDevuelven404O400() throws Exception {
        Estancia e1 = estancia("1000AAA", LocalDateTime.of(2026, 2, 1, 9, 0), null);
        Estancia e2 = estancia("2000BBB", LocalDateTime.of(2026, 2, 1, 8, 0), LocalDateTime.of(2026, 2, 1, 12, 0));

        mockMvc.perform(get(BASE).header(AUTH, bearerEnfermero()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get(BASE + "/" + e2.getId()).header(AUTH, bearerMedico()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(e2.getId()))
                .andExpect(jsonPath("$.matricula").value("2000BBB"))
                .andExpect(jsonPath("$.horaLlegada").value("2026-02-01T08:00:00"))
                .andExpect(jsonPath("$.horaSalida").value("2026-02-01T12:00:00"));

        mockMvc.perform(get(BASE + "/" + (Math.max(e1.getId(), e2.getId()) + 999)).header(AUTH, bearerMedico()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(get(BASE + "/no-numerico").header(AUTH, bearerMedico()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    // ---------- PUT /parking/estancia/{id} ----------

    @Test
    void updateActualizaYControlaErrores() throws Exception {
        Estancia e1 = estancia("1111AAA", LocalDateTime.of(2026, 3, 1, 8, 0), null);
        estancia("2222BBB", LocalDateTime.of(2026, 3, 1, 9, 0), null);

        // Cierra la estancia y normaliza la matrícula
        mockMvc.perform(put(BASE + "/" + e1.getId())
                        .header(AUTH, bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body(" 1111aaa ", LocalDateTime.of(2026, 3, 1, 7, 30),
                                LocalDateTime.of(2026, 3, 1, 14, 0)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(e1.getId()))
                .andExpect(jsonPath("$.matricula").value("1111AAA"))
                .andExpect(jsonPath("$.horaLlegada").value("2026-03-01T07:30:00"))
                .andExpect(jsonPath("$.horaSalida").value("2026-03-01T14:00:00"));

        // Reabrirla con la matrícula de otro coche que ya está dentro -> 409
        mockMvc.perform(put(BASE + "/" + e1.getId())
                        .header(ApiKeyAuthenticationFilter.API_KEY_HEADER, apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("2222bbb", LocalDateTime.of(2026, 3, 1, 7, 30), null))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // Reabrirla con su propia matrícula sí es válido
        mockMvc.perform(put(BASE + "/" + e1.getId())
                        .header(AUTH, bearerEnfermero())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("1111AAA", LocalDateTime.of(2026, 3, 1, 7, 30), null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.horaSalida").value(nullValue()));

        // Salida anterior a la llegada -> 400
        mockMvc.perform(put(BASE + "/" + e1.getId())
                        .header(AUTH, bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("1111AAA", LocalDateTime.of(2026, 3, 1, 10, 0),
                                LocalDateTime.of(2026, 3, 1, 9, 0)))))
                .andExpect(status().isBadRequest());

        // Datos inválidos (sin matrícula ni horaLlegada) -> 400 con errores por campo
        mockMvc.perform(put(BASE + "/" + e1.getId())
                        .header(AUTH, bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("", null, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.matricula").exists())
                .andExpect(jsonPath("$.fieldErrors.horaLlegada").exists());

        // ID inexistente -> 404
        mockMvc.perform(put(BASE + "/999999")
                        .header(AUTH, bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("8888XXX", LocalDateTime.of(2026, 3, 1, 7, 0), null))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    // ---------- DELETE /parking/estancia/{id} ----------

    @Test
    void deleteEliminaYDevuelve204O404() throws Exception {
        Estancia e = estancia("4444DDD", haceHoras(3), null);

        mockMvc.perform(delete(BASE + "/" + e.getId()).header(AUTH, bearerEnfermero()))
                .andExpect(status().isNoContent());

        assertThat(estanciaRepository.existsById(e.getId())).isFalse();

        mockMvc.perform(delete(BASE + "/" + e.getId()).header(AUTH, bearerEnfermero()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    // ---------- GET /parking/estancia/dentro[/{profesionalId}] ----------

    @Test
    void cochesDentroGlobalOrdenadoPorLlegada() throws Exception {
        estancia("3000CCC", haceHoras(1), null);
        estancia("1000AAA", haceHoras(5), null);
        estancia("2000BBB", haceHoras(3), null);
        estancia("9000ZZZ", haceHoras(10), haceHoras(9));

        mockMvc.perform(get(BASE + "/dentro").header(AUTH, bearerMedico()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].matricula").value("1000AAA"))
                .andExpect(jsonPath("$[1].matricula").value("2000BBB"))
                .andExpect(jsonPath("$[2].matricula").value("3000CCC"))
                .andExpect(jsonPath("$[0].horaSalida").value(nullValue()));
    }

    @Test
    void cochesDentroPorProfesionalFiltraPorSusMatriculas() throws Exception {
        registrar("1000AAA", 7L);
        registrar("2000BBB", 7L);
        registrar("3000CCC", 8L);
        estancia("2000BBB", haceHoras(2), null);
        estancia("1000AAA", haceHoras(4), null);
        estancia("3000CCC", haceHoras(6), null);
        estancia("1000AAA", haceHoras(20), haceHoras(18));

        mockMvc.perform(get(BASE + "/dentro/7").header(AUTH, bearerEnfermero()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].matricula").value("1000AAA"))
                .andExpect(jsonPath("$[1].matricula").value("2000BBB"));

        mockMvc.perform(get(BASE + "/dentro/999").header(AUTH, bearerEnfermero()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get(BASE + "/dentro/no-numerico").header(AUTH, bearerEnfermero()))
                .andExpect(status().isBadRequest());
    }

    // ---------- POST /parking/estancia/sale ----------

    @Test
    void saleRegistraSalidaYNormalizaMatricula() throws Exception {
        registrar("1234ABC", 1L);
        Estancia abierta = estancia("1234ABC", haceHoras(2), null);
        LocalDateTime antes = LocalDateTime.now().minusSeconds(1);

        MvcResult result = mockMvc.perform(post(BASE + "/sale")
                        .header(AUTH, bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("matricula", "  1234abc "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(abierta.getId()))
                .andExpect(jsonPath("$.matricula").value("1234ABC"))
                .andExpect(jsonPath("$.horaSalida").isNotEmpty())
                .andReturn();

        LocalDateTime salida = LocalDateTime.parse(json(result).get("horaSalida").asString());
        assertThat(salida).isAfterOrEqualTo(antes).isBeforeOrEqualTo(LocalDateTime.now().plusSeconds(1));
        assertThat(estanciaRepository.findById(abierta.getId()).orElseThrow().getHoraSalida()).isNotNull();

        // Ya ha salido -> 404
        mockMvc.perform(post(BASE + "/sale")
                        .header(AUTH, bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("matricula", "1234ABC"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void saleFuncionaAunqueLaMatriculaSeHayaBorrado() throws Exception {
        MatriculaRegistrada m = registrar("7777GGG", 4L);
        Estancia abierta = estancia("7777GGG", haceHoras(1), null);
        matriculaRegistradaRepository.deleteById(m.getId());

        mockMvc.perform(post(BASE + "/sale")
                        .header(ApiKeyAuthenticationFilter.API_KEY_HEADER, apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("matricula", "7777ggg"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(abierta.getId()))
                .andExpect(jsonPath("$.horaSalida").isNotEmpty());
    }

    @Test
    void saleDevuelve404SiNoEstaDentroY400SiMatriculaEnBlanco() throws Exception {
        registrar("1234ABC", 1L);

        mockMvc.perform(post(BASE + "/sale")
                        .header(AUTH, bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("matricula", "1234ABC"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(post(BASE + "/sale")
                        .header(AUTH, bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("matricula", "   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.matricula").exists());
    }

    // ---------- GET /parking/estancia/historial/{profesionalId} ----------

    @Test
    void historialDevuelveEstanciasDelProfesionalOrdenadasDesc() throws Exception {
        registrar("1000AAA", 7L);
        registrar("2000BBB", 7L);
        registrar("3000CCC", 8L);
        estancia("1000AAA", LocalDateTime.of(2026, 4, 1, 8, 0), LocalDateTime.of(2026, 4, 1, 10, 0));
        estancia("2000BBB", LocalDateTime.of(2026, 4, 3, 8, 0), null);
        estancia("1000AAA", LocalDateTime.of(2026, 4, 2, 8, 0), LocalDateTime.of(2026, 4, 2, 18, 0));
        estancia("3000CCC", LocalDateTime.of(2026, 4, 4, 8, 0), null);

        mockMvc.perform(get(BASE + "/historial/7").header(AUTH, bearerMedico()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].matricula").value("2000BBB"))
                .andExpect(jsonPath("$[0].horaLlegada").value("2026-04-03T08:00:00"))
                .andExpect(jsonPath("$[0].horaSalida").value(nullValue()))
                .andExpect(jsonPath("$[1].horaLlegada").value("2026-04-02T08:00:00"))
                .andExpect(jsonPath("$[1].horaSalida").value("2026-04-02T18:00:00"))
                .andExpect(jsonPath("$[2].horaLlegada").value("2026-04-01T08:00:00"));

        mockMvc.perform(get(BASE + "/historial/999").header(AUTH, bearerMedico()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
