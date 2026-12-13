package com.example.clinica.controller;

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
import com.example.clinica.security.JwtPrincipal;
import com.example.clinica.security.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerIntegrationTest {

    private static final String BASE = "/api/v1/clinica/auth";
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

    @Value("${app.jwt.secret}") private String jwtSecret;
    @Value("${app.jwt.issuer}") private String jwtIssuer;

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
    }

    // ---------- helpers ----------

    private Map<String, Object> registerBody(String username, String rol, String nombre) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("password", PASSWORD);
        body.put("rol", rol);
        if (nombre != null) {
            body.put("nombre", nombre);
        }
        return body;
    }

    private Map<String, Object> registerBody(String username, String rol, String nombre, String numeroRegistro) {
        Map<String, Object> body = registerBody(username, rol, nombre);
        body.put("numeroRegistro", numeroRegistro);
        return body;
    }

    private MvcResult postJson(String path, Object body, int expectedStatus) throws Exception {
        return mockMvc.perform(post(BASE + path).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().is(expectedStatus)).andReturn();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private Usuario persistUser(String username, Rol rol) {
        return usuarioRepository.save(new Usuario(username, passwordEncoder.encode(PASSWORD), rol));
    }

    // ---------- register ----------

    @Test
    void registerComoPacienteCreaUsuarioYPacienteVinculado() throws Exception {
        MvcResult result = postJson("/register", registerBody("  ana  ", "PACIENTE", "  Ana García  "), 201);
        JsonNode json = json(result);

        assertThat(json.get("tokenType").asString()).isEqualTo("Bearer");
        assertThat(json.get("expiresIn").asLong()).isEqualTo(3600L);
        JsonNode user = json.get("user");
        assertThat(user.properties()).extracting(Map.Entry::getKey).containsExactly("id", "username", "rol");
        assertThat(user.get("username").asString()).isEqualTo("ana");
        assertThat(user.get("rol").asString()).isEqualTo("PACIENTE");
        assertThat(result.getResponse().getContentAsString()).doesNotContain(PASSWORD).doesNotContain("$2a$");

        JwtPrincipal principal = jwtService.parseAndValidate(json.get("accessToken").asString());
        assertThat(principal).isEqualTo(new JwtPrincipal(user.get("id").asLong(), "ana", Rol.PACIENTE));

        Usuario stored = usuarioRepository.findByUsernameIgnoreCase("ana").orElseThrow();
        assertThat(passwordEncoder.matches(PASSWORD, stored.getPassword())).isTrue();
        assertThat(stored.getRol()).isEqualTo(Rol.PACIENTE);

        Paciente paciente = pacienteRepository.findByUsuarioId(stored.getId()).orElseThrow();
        assertThat(paciente.getNombre()).isEqualTo("Ana García");
        assertThat(profesionalRepository.existsByUsuarioId(stored.getId())).isFalse();
    }

    @Test
    void registerComoMedicoCreaUsuarioYMedicoVinculadoConNumeroRegistroRecortado() throws Exception {
        MvcResult result = postJson("/register",
                registerBody("drmartin", "MEDICO", "Dr. Martín Ruiz", "  COL-28/1234  "), 201);
        JsonNode user = json(result).get("user");
        assertThat(user.properties()).extracting(Map.Entry::getKey).containsExactly("id", "username", "rol");
        assertThat(user.get("rol").asString()).isEqualTo("MEDICO");
        assertThat(jwtService.parseAndValidate(json(result).get("accessToken").asString()).rol())
                .isEqualTo(Rol.MEDICO);

        Usuario stored = usuarioRepository.findByUsernameIgnoreCase("drmartin").orElseThrow();
        assertThat(stored.getRol()).isEqualTo(Rol.MEDICO);
        Medico medico = medicoRepository.findByUsuarioId(stored.getId()).orElseThrow();
        assertThat(medico.getNombre()).isEqualTo("Dr. Martín Ruiz");
        assertThat(medico.getNumeroRegistro()).isEqualTo("COL-28/1234");
        assertThat(profesionalRepository.findByUsuarioId(stored.getId())).get().isInstanceOf(Medico.class);
        assertThat(enfermeroRepository.findByUsuarioId(stored.getId())).isEmpty();
        assertThat(pacienteRepository.existsByUsuarioId(stored.getId())).isFalse();
    }

    @Test
    void registerComoEnfermeroCreaUsuarioYEnfermeroVinculado() throws Exception {
        MvcResult result = postJson("/register", registerBody("sara", "ENFERMERO", " Sara Gil "), 201);
        JsonNode user = json(result).get("user");
        assertThat(user.get("rol").asString()).isEqualTo("ENFERMERO");
        assertThat(jwtService.parseAndValidate(json(result).get("accessToken").asString()).rol())
                .isEqualTo(Rol.ENFERMERO);

        Usuario stored = usuarioRepository.findByUsernameIgnoreCase("sara").orElseThrow();
        assertThat(stored.getRol()).isEqualTo(Rol.ENFERMERO);
        Enfermero enfermero = enfermeroRepository.findByUsuarioId(stored.getId()).orElseThrow();
        assertThat(enfermero.getNombre()).isEqualTo("Sara Gil");
        assertThat(profesionalRepository.findByUsuarioId(stored.getId())).get().isInstanceOf(Enfermero.class);
        assertThat(medicoRepository.findByUsuarioId(stored.getId())).isEmpty();
        assertThat(pacienteRepository.existsByUsuarioId(stored.getId())).isFalse();
    }

    @Test
    void registerSinNombreUsaUsernameComoNombre() throws Exception {
        postJson("/register", registerBody("pepe", "PACIENTE", null), 201);
        postJson("/register", registerBody("lucia", "MEDICO", "   ", "R-LUCIA"), 201);
        postJson("/register", registerBody("tomas", "ENFERMERO", null), 201);

        Usuario pepe = usuarioRepository.findByUsernameIgnoreCase("pepe").orElseThrow();
        assertThat(pacienteRepository.findByUsuarioId(pepe.getId()).orElseThrow().getNombre()).isEqualTo("pepe");
        Usuario lucia = usuarioRepository.findByUsernameIgnoreCase("lucia").orElseThrow();
        assertThat(medicoRepository.findByUsuarioId(lucia.getId()).orElseThrow().getNombre()).isEqualTo("lucia");
        Usuario tomas = usuarioRepository.findByUsernameIgnoreCase("tomas").orElseThrow();
        assertThat(enfermeroRepository.findByUsuarioId(tomas.getId()).orElseThrow().getNombre()).isEqualTo("tomas");
    }

    @Test
    void registerUsernameDuplicadoIgnorandoMayusculasDevuelve409() throws Exception {
        postJson("/register", registerBody("Dup", "PACIENTE", null), 201);
        MvcResult r = postJson("/register", registerBody("dUP", "MEDICO", null, "R-DUP"), 409);
        assertThat(json(r).get("status").asInt()).isEqualTo(409);
        assertThat(json(r).get("message").asString()).isEqualTo("Ya existe un usuario con ese username");
        assertThat(usuarioRepository.count()).isEqualTo(1);
        assertThat(profesionalRepository.count()).isZero();
    }

    @Test
    void registerMedicoSinNumeroRegistroDevuelve400SinCrearUsuario() throws Exception {
        MvcResult r = postJson("/register", registerBody("drsin", "MEDICO", null), 400);
        assertThat(json(r).get("message").asString())
                .isEqualTo("El número de registro es obligatorio para el rol MEDICO");
        MvcResult blank = postJson("/register", registerBody("drblank", "MEDICO", null, "   "), 400);
        assertThat(json(blank).get("message").asString())
                .isEqualTo("El número de registro es obligatorio para el rol MEDICO");
        assertThat(usuarioRepository.count()).isZero();
        assertThat(profesionalRepository.count()).isZero();
    }

    @Test
    void registerMedicoConNumeroRegistroDuplicadoDevuelve409SinCrearUsuario() throws Exception {
        postJson("/register", registerBody("dr1", "MEDICO", null, "COL-1"), 201);
        MvcResult r = postJson("/register", registerBody("dr2", "MEDICO", null, "  COL-1 "), 409);
        assertThat(json(r).get("message").asString()).isEqualTo("Ya existe un médico con ese número de registro");
        assertThat(usuarioRepository.findByUsernameIgnoreCase("dr2")).isEmpty();
        assertThat(usuarioRepository.count()).isEqualTo(1);
        assertThat(medicoRepository.count()).isEqualTo(1);
    }

    @Test
    void registerNoMedicoConNumeroRegistroDevuelve400SinCrearUsuario() throws Exception {
        for (String rol : new String[] {"PACIENTE", "ENFERMERO"}) {
            MvcResult r = postJson("/register", registerBody("u" + rol.toLowerCase(), rol, null, "R-1"), 400);
            assertThat(json(r).get("message").asString())
                    .isEqualTo("El número de registro solo puede indicarse para el rol MEDICO");
        }
        assertThat(usuarioRepository.count()).isZero();
        assertThat(pacienteRepository.count()).isZero();
        assertThat(profesionalRepository.count()).isZero();
    }

    @Test
    void registerNoMedicoConNumeroRegistroEnBlancoSeAcepta() throws Exception {
        postJson("/register", registerBody("pac", "PACIENTE", null, "  "), 201);
        postJson("/register", registerBody("enf", "ENFERMERO", null, ""), 201);
        assertThat(usuarioRepository.count()).isEqualTo(2);
    }

    @Test
    void registerConNumeroRegistroDemasiadoLargoDevuelve400() throws Exception {
        MvcResult r = postJson("/register", registerBody("drlargo", "MEDICO", null, "x".repeat(101)), 400);
        assertThat(json(r).get("fieldErrors").has("numeroRegistro")).isTrue();
        assertThat(usuarioRepository.count()).isZero();
    }

    @Test
    void registerConDatosInvalidosDevuelve400() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", " ");
        body.put("password", "corta");
        body.put("nombre", "x".repeat(151));
        MvcResult r = postJson("/register", body, 400);
        JsonNode fieldErrors = json(r).get("fieldErrors");
        assertThat(fieldErrors.has("username")).isTrue();
        assertThat(fieldErrors.has("password")).isTrue();
        assertThat(fieldErrors.has("rol")).isTrue();
        assertThat(fieldErrors.has("nombre")).isTrue();
        assertThat(usuarioRepository.count()).isZero();
    }

    @Test
    void registerConRolNoPermitidoDevuelve400() throws Exception {
        postJson("/register", registerBody("hacker", "ADMIN", null), 400);
        postJson("/register", registerBody("antiguo", "PROFESIONAL", null), 400);
        assertThat(usuarioRepository.count()).isZero();
    }

    @Test
    void registerConJsonMalFormadoDevuelve400() throws Exception {
        mockMvc.perform(post(BASE + "/register").contentType(MediaType.APPLICATION_JSON).content("{malformado"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    // ---------- login ----------

    @Test
    void loginPorUsernameDevuelveToken() throws Exception {
        postJson("/register", registerBody("login", "MEDICO", null, "R-LOGIN"), 201);

        MvcResult r = postJson("/login", Map.of("username", " LOGIN ", "password", PASSWORD), 200);
        JsonNode json = json(r);
        assertThat(json.get("tokenType").asString()).isEqualTo("Bearer");
        assertThat(json.get("user").get("username").asString()).isEqualTo("login");
        assertThat(json.get("user").get("rol").asString()).isEqualTo("MEDICO");
        JwtPrincipal principal = jwtService.parseAndValidate(json.get("accessToken").asString());
        assertThat(principal.username()).isEqualTo("login");
        assertThat(principal.rol()).isEqualTo(Rol.MEDICO);
    }

    @Test
    void loginComoEnfermeroDevuelveTokenConRolEnfermero() throws Exception {
        postJson("/register", registerBody("enfe", "ENFERMERO", null), 201);

        MvcResult r = postJson("/login", Map.of("username", "Enfe", "password", PASSWORD), 200);
        JsonNode json = json(r);
        assertThat(json.get("user").get("rol").asString()).isEqualTo("ENFERMERO");
        assertThat(jwtService.parseAndValidate(json.get("accessToken").asString()).rol()).isEqualTo(Rol.ENFERMERO);
    }

    @Test
    void loginConPasswordIncorrectaDevuelve401() throws Exception {
        postJson("/register", registerBody("login", "PACIENTE", null), 201);
        MvcResult r = postJson("/login", Map.of("username", "login", "password", "Incorrecta999"), 401);
        assertThat(json(r).get("message").asString()).isEqualTo("Credenciales inválidas");
    }

    @Test
    void loginConUsuarioInexistenteDevuelve401() throws Exception {
        MvcResult r = postJson("/login", Map.of("username", "nadie", "password", PASSWORD), 401);
        assertThat(json(r).get("message").asString()).isEqualTo("Credenciales inválidas");
    }

    @Test
    void loginSinCamposDevuelve400() throws Exception {
        MvcResult r = postJson("/login", Map.of("username", "", "password", ""), 400);
        assertThat(json(r).get("fieldErrors").has("username")).isTrue();
        assertThat(json(r).get("fieldErrors").has("password")).isTrue();
    }

    // ---------- me ----------

    @Test
    void meConTokenValidoDevuelvePerfil() throws Exception {
        MvcResult reg = postJson("/register", registerBody("yo", "PACIENTE", null), 201);
        String token = json(reg).get("accessToken").asString();

        mockMvc.perform(get(BASE + "/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.username").value("yo"))
                .andExpect(jsonPath("$.rol").value("PACIENTE"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void meConMedicoYEnfermeroDevuelvePerfilConSuRol() throws Exception {
        postJson("/register", registerBody("medme", "MEDICO", null, "R-ME"), 201);
        postJson("/register", registerBody("enfme", "ENFERMERO", null), 201);

        for (String[] caso : new String[][] {{"medme", "MEDICO"}, {"enfme", "ENFERMERO"}}) {
            MvcResult login = postJson("/login", Map.of("username", caso[0], "password", PASSWORD), 200);
            String token = json(login).get("accessToken").asString();
            mockMvc.perform(get(BASE + "/me").header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").isNumber())
                    .andExpect(jsonPath("$.username").value(caso[0]))
                    .andExpect(jsonPath("$.rol").value(caso[1]))
                    .andExpect(jsonPath("$.numeroRegistro").doesNotExist())
                    .andExpect(jsonPath("$.password").doesNotExist());
        }
    }

    @Test
    void meSinTokenDevuelve401() throws Exception {
        mockMvc.perform(get(BASE + "/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value(BASE + "/me"));
    }

    @Test
    void meConTokenManipuladoDevuelve401() throws Exception {
        MvcResult reg = postJson("/register", registerBody("tamper", "PACIENTE", null), 201);
        String token = json(reg).get("accessToken").asString();
        String[] parts = token.split("\\.");
        char first = parts[2].charAt(0);
        String tampered = parts[0] + "." + parts[1] + "." + (first == 'A' ? 'B' : 'A') + parts[2].substring(1);

        mockMvc.perform(get(BASE + "/me").header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void meConTokenExpiradoDevuelve401() throws Exception {
        Usuario u = persistUser("expirado", Rol.PACIENTE);
        String expired = Jwts.builder()
                .issuer(jwtIssuer).subject(u.getUsername())
                .claim("uid", u.getId()).claim("role", u.getRol().name())
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();

        mockMvc.perform(get(BASE + "/me").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void usernameNormalizadoEsConsistenteEnRegistroLoginTokenYMe() throws Exception {
        MvcResult reg = postJson("/register", registerBody("  Ana  ", "PACIENTE", "Ana López"), 201);
        JsonNode regJson = json(reg);
        assertThat(regJson.get("user").get("username").asString()).isEqualTo("ana");
        assertThat(jwtService.parseAndValidate(regJson.get("accessToken").asString()).username()).isEqualTo("ana");

        MvcResult loginLower = postJson("/login", Map.of("username", "ana", "password", PASSWORD), 200);
        MvcResult loginUpper = postJson("/login", Map.of("username", "  ANA  ", "password", PASSWORD), 200);
        String tokenUpper = json(loginUpper).get("accessToken").asString();

        assertThat(json(loginLower).get("user").get("username").asString()).isEqualTo("ana");
        assertThat(json(loginUpper).get("user").get("username").asString()).isEqualTo("ana");
        assertThat(jwtService.parseAndValidate(tokenUpper).username()).isEqualTo("ana");

        mockMvc.perform(get(BASE + "/me").header("Authorization", "Bearer " + tokenUpper))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ana"))
                .andExpect(jsonPath("$.rol").value("PACIENTE"));
    }

    @Test
    void meConUsuarioEliminadoDevuelve404() throws Exception {
        MvcResult reg = postJson("/register", registerBody("borrado", "PACIENTE", null), 201);
        String token = json(reg).get("accessToken").asString();
        pacienteRepository.deleteAllInBatch();
        usuarioRepository.deleteAllInBatch();

        mockMvc.perform(get(BASE + "/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());
    }

    @Test
    void endpointUsersYaNoExiste() throws Exception {
        String token = jwtService.generateToken(persistUser("prof", Rol.MEDICO));
        mockMvc.perform(post(BASE + "/users").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());
    }
}
