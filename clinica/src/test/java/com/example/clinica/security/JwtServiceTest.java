package com.example.clinica.security;

import com.example.clinica.model.Rol;
import com.example.clinica.model.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.IncorrectClaimException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "test-jwt-secret-key-at-least-32-bytes-long-for-hs256-tests";
    private static final String ISSUER = "clinica-service";

    private JwtService jwtService;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(props(SECRET, 3_600_000L, ISSUER));
        usuario = new Usuario();
        usuario.setId(42L);
        usuario.setUsername("paciente1");
        usuario.setRol(Rol.PACIENTE);
    }

    private static JwtProperties props(String secret, long expirationMs, String issuer) {
        JwtProperties p = new JwtProperties();
        p.setSecret(secret);
        p.setExpirationMs(expirationMs);
        p.setIssuer(issuer);
        return p;
    }

    @Test
    void generaTokenConClaimsEsperados() {
        String token = jwtService.generateToken(usuario);

        // Validación independiente, como haría otro microservicio (p.ej. Garaje) con la clave compartida
        Claims claims = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .build().parseSignedClaims(token).getPayload();

        assertThat(claims.getSubject()).isEqualTo("paciente1");
        assertThat(claims.getIssuer()).isEqualTo(ISSUER);
        assertThat(claims.get("uid", Number.class).longValue()).isEqualTo(42L);
        assertThat(claims.get("role", String.class)).isEqualTo("PACIENTE");
        assertThat(claims.getIssuedAt()).isNotNull();
        assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
        assertThat(jwtService.getExpirationSeconds()).isEqualTo(3600L);
    }

    @Test
    void parseAndValidateDevuelvePrincipal() {
        JwtPrincipal principal = jwtService.parseAndValidate(jwtService.generateToken(usuario));
        assertThat(principal).isEqualTo(new JwtPrincipal(42L, "paciente1", Rol.PACIENTE));
    }

    @Test
    void generaTokenParaMedico() {
        usuario.setRol(Rol.MEDICO);
        String token = jwtService.generateToken(usuario);
        assertThat(roleClaim(token)).isEqualTo("MEDICO");
        assertThat(jwtService.parseAndValidate(token).rol()).isEqualTo(Rol.MEDICO);
    }

    @Test
    void generaTokenParaEnfermero() {
        usuario.setRol(Rol.ENFERMERO);
        String token = jwtService.generateToken(usuario);
        assertThat(roleClaim(token)).isEqualTo("ENFERMERO");
        assertThat(jwtService.parseAndValidate(token).rol()).isEqualTo(Rol.ENFERMERO);
    }

    @Test
    void rechazaRolDesconocido() {
        assertThatThrownBy(() -> jwtService.parseAndValidate(tokenConRol("ADMIN"))).isInstanceOf(JwtException.class);
    }

    @Test
    void rechazaRolProfesionalAntiguo() {
        assertThatThrownBy(() -> jwtService.parseAndValidate(tokenConRol("PROFESIONAL")))
                .isInstanceOf(JwtException.class);
    }

    private static String tokenConRol(String role) {
        return Jwts.builder()
                .issuer(ISSUER).subject("paciente1")
                .claim("uid", 42L).claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();
    }

    private static String roleClaim(String token) {
        return Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .build().parseSignedClaims(token).getPayload().get("role", String.class);
    }

    @Test
    void rechazaFirmaManipulada() {
        String token = jwtService.generateToken(usuario);
        String[] parts = token.split("\\.");
        char last = parts[2].charAt(0);
        String tampered = parts[0] + "." + parts[1] + "." + (last == 'A' ? 'B' : 'A') + parts[2].substring(1);
        assertThatThrownBy(() -> jwtService.parseAndValidate(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void rechazaTokenFirmadoConOtraClave() {
        JwtService otro = new JwtService(props("otra-clave-distinta-de-al-menos-32-bytes-de-longitud!!", 60_000L, ISSUER));
        String token = otro.generateToken(usuario);
        assertThatThrownBy(() -> jwtService.parseAndValidate(token)).isInstanceOf(SignatureException.class);
    }

    @Test
    void rechazaTokenExpirado() {
        String token = Jwts.builder()
                .issuer(ISSUER).subject("paciente1")
                .claim("uid", 42L).claim("role", "PACIENTE")
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();
        assertThatThrownBy(() -> jwtService.parseAndValidate(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void rechazaTokenSinExpiracion() {
        String token = Jwts.builder()
                .issuer(ISSUER).subject("paciente1")
                .claim("uid", 42L).claim("role", "PACIENTE")
                .issuedAt(new Date())
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();
        assertThatThrownBy(() -> jwtService.parseAndValidate(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void rechazaIssuerDistinto() {
        JwtService otroIssuer = new JwtService(props(SECRET, 60_000L, "otro-servicio"));
        String token = otroIssuer.generateToken(usuario);
        assertThatThrownBy(() -> jwtService.parseAndValidate(token)).isInstanceOf(IncorrectClaimException.class);
    }

    @Test
    void fallaConClaveDemasiadoCorta() {
        assertThatThrownBy(() -> new JwtService(props("demasiado-corta", 60_000L, ISSUER)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void fallaSinClave() {
        assertThatThrownBy(() -> new JwtService(props("  ", 60_000L, ISSUER)))
                .isInstanceOf(IllegalStateException.class);
    }
}
