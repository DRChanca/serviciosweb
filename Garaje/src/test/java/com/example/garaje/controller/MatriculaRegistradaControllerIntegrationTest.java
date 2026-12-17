package com.example.garaje.controller;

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
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class MatriculaRegistradaControllerIntegrationTest {

    private static final String BASE = "/parking/matricula";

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

    private Map<String, Object> body(String matricula, Long profesionalId) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("matricula", matricula);
        map.put("profesionalId", profesionalId);
        return map;
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    // ---------- Seguridad ----------

    @Test
    void actuatorHealthEsPublico() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void sinCredencialesDevuelve401() throws Exception {
        mockMvc.perform(get(BASE))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value(BASE));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body("1234ABC", 1L))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void jwtManipuladoOExpiradoYApiKeyInvalidaDevuelven401() throws Exception {
        String token = tokenFor("drmartin", 1L, "MEDICO");
        String[] parts = token.split("\\.");
        char first = parts[2].charAt(0);
        String tampered = parts[0] + "." + parts[1] + "." + (first == 'A' ? 'B' : 'A') + parts[2].substring(1);

        mockMvc.perform(get(BASE).header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized());

        String expired = Jwts.builder()
                .issuer(jwtIssuer).subject("drmartin").claim("uid", 1L).claim("role", "MEDICO")
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();

        mockMvc.perform(get(BASE).header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get(BASE).header(ApiKeyAuthenticationFilter.API_KEY_HEADER, "clave-incorrecta"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void jwtConRolPacienteDevuelve403() throws Exception {
        mockMvc.perform(get(BASE).header("Authorization", bearerPaciente()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.path").value(BASE));

        mockMvc.perform(post(BASE).header("Authorization", bearerPaciente())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body("1234ABC", 1L))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void accesoValidoConJwtMedicoEnfermeroYApiKey() throws Exception {
        mockMvc.perform(get(BASE).header("Authorization", bearerMedico()))
                .andExpect(status().isOk());

        mockMvc.perform(get(BASE).header("Authorization", bearerEnfermero()))
                .andExpect(status().isOk());

        mockMvc.perform(get(BASE).header(ApiKeyAuthenticationFilter.API_KEY_HEADER, apiKey))
                .andExpect(status().isOk());
    }

    // ---------- POST /parking/matricula ----------

    @Test
    void createDevuelve201YNormalizaMatricula() throws Exception {
        MvcResult result = mockMvc.perform(post(BASE)
                        .header("Authorization", bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body("  1234 bcd  ", 10L))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.matricula").value("1234 BCD"))
                .andExpect(jsonPath("$.profesionalId").value(10))
                .andReturn();

        Long id = json(result).get("id").asLong();
        MatriculaRegistrada stored = matriculaRegistradaRepository.findById(id).orElseThrow();
        assertThat(stored.getMatricula()).isEqualTo("1234 BCD");
        assertThat(stored.getProfesionalId()).isEqualTo(10L);
    }

    @Test
    void createDuplicadoIgnorandoMayusculasDevuelve409() throws Exception {
        matriculaRegistradaRepository.saveAndFlush(new MatriculaRegistrada("1111AAA", 5L));

        mockMvc.perform(post(BASE)
                        .header(ApiKeyAuthenticationFilter.API_KEY_HEADER, apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body("  1111aaa  ", 6L))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        assertThat(matriculaRegistradaRepository.count()).isEqualTo(1);
    }

    @Test
    void createConDatosInvalidosYJsonMalFormadoDevuelve400() throws Exception {
        MvcResult invalid = mockMvc.perform(post(BASE)
                        .header("Authorization", bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body("   ", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andReturn();

        JsonNode fieldErrors = json(invalid).get("fieldErrors");
        assertThat(fieldErrors.has("matricula")).isTrue();
        assertThat(fieldErrors.has("profesionalId")).isTrue();

        mockMvc.perform(post(BASE)
                        .header("Authorization", bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body("A".repeat(21), 1L))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.matricula").exists());

        mockMvc.perform(post(BASE)
                        .header("Authorization", bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{malformado"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    // ---------- GET /parking/matricula, GET /parking/matricula/{id}, GET /parking/matricula/profesional/{id}[/count] ----------

    @Test
    void findAllYFindByIdFuncionanYDevuelven404O400() throws Exception {
        MatriculaRegistrada m1 = matriculaRegistradaRepository.saveAndFlush(new MatriculaRegistrada("1000AAA", 1L));
        MatriculaRegistrada m2 = matriculaRegistradaRepository.saveAndFlush(new MatriculaRegistrada("2000BBB", 2L));

        mockMvc.perform(get(BASE).header("Authorization", bearerEnfermero()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get(BASE + "/" + m1.getId()).header("Authorization", bearerMedico()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(m1.getId()))
                .andExpect(jsonPath("$.matricula").value("1000AAA"))
                .andExpect(jsonPath("$.profesionalId").value(1));

        mockMvc.perform(get(BASE + "/" + (m2.getId() + 999)).header("Authorization", bearerMedico()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(get(BASE + "/no-numerico").header("Authorization", bearerMedico()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void findByProfesionalIdYCountDevuelvenResultadosDelProfesional() throws Exception {
        matriculaRegistradaRepository.saveAndFlush(new MatriculaRegistrada("1111AAA", 7L));
        matriculaRegistradaRepository.saveAndFlush(new MatriculaRegistrada("2222BBB", 7L));
        matriculaRegistradaRepository.saveAndFlush(new MatriculaRegistrada("3333CCC", 8L));

        mockMvc.perform(get(BASE + "/profesional/7").header("Authorization", bearerMedico()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get(BASE + "/profesional/7/count").header(ApiKeyAuthenticationFilter.API_KEY_HEADER, apiKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profesionalId").value(7))
                .andExpect(jsonPath("$.count").value(2));

        mockMvc.perform(get(BASE + "/profesional/999").header("Authorization", bearerMedico()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get(BASE + "/profesional/999/count").header("Authorization", bearerMedico()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profesionalId").value(999))
                .andExpect(jsonPath("$.count").value(0));
    }

    // ---------- PUT /parking/matricula/{id} ----------

    @Test
    void updateActualizaYControlaConflictosY404() throws Exception {
        MatriculaRegistrada m1 = matriculaRegistradaRepository.saveAndFlush(new MatriculaRegistrada("1111AAA", 10L));
        matriculaRegistradaRepository.saveAndFlush(new MatriculaRegistrada("2222BBB", 20L));

        // Cambio de matrícula y profesionalId con normalización
        mockMvc.perform(put(BASE + "/" + m1.getId())
                        .header("Authorization", bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body("  9999 zzz  ", 15L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(m1.getId()))
                .andExpect(jsonPath("$.matricula").value("9999 ZZZ"))
                .andExpect(jsonPath("$.profesionalId").value(15));

        // Misma matrícula con distinto profesionalId (no debe fallar por conflicto consigo misma)
        mockMvc.perform(put(BASE + "/" + m1.getId())
                        .header(ApiKeyAuthenticationFilter.API_KEY_HEADER, apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body("9999 zzz", 16L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profesionalId").value(16));

        // Conflicto con otra existente
        mockMvc.perform(put(BASE + "/" + m1.getId())
                        .header("Authorization", bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body("2222bbb", 16L))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // ID inexistente
        mockMvc.perform(put(BASE + "/999999")
                        .header("Authorization", bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body("8888XXX", 1L))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        // Datos inválidos
        mockMvc.perform(put(BASE + "/" + m1.getId())
                        .header("Authorization", bearerMedico())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body("", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.matricula").exists())
                .andExpect(jsonPath("$.fieldErrors.profesionalId").exists());
    }

    // ---------- DELETE /parking/matricula/{id} ----------

    @Test
    void deleteEliminaYDevuelve204O404() throws Exception {
        MatriculaRegistrada m = matriculaRegistradaRepository.saveAndFlush(new MatriculaRegistrada("4444DDD", 3L));

        mockMvc.perform(delete(BASE + "/" + m.getId()).header("Authorization", bearerEnfermero()))
                .andExpect(status().isNoContent());

        assertThat(matriculaRegistradaRepository.existsById(m.getId())).isFalse();

        mockMvc.perform(get(BASE + "/" + m.getId()).header("Authorization", bearerEnfermero()))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete(BASE + "/" + m.getId()).header("Authorization", bearerEnfermero()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
