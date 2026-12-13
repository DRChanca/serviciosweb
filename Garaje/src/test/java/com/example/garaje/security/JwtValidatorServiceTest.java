package com.example.garaje.security;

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

class JwtValidatorServiceTest {

    private static final String SECRET = "test-jwt-secret-key-at-least-32-bytes-long-for-hs256-tests";
    private static final String ISSUER = "clinica-service";

    private JwtValidatorService validator;

    @BeforeEach
    void setUp() {
        validator = new JwtValidatorService(props(SECRET, ISSUER));
    }

    private static JwtProperties props(String secret, String issuer) {
        JwtProperties p = new JwtProperties();
        p.setSecret(secret);
        p.setIssuer(issuer);
        return p;
    }

    private static String signToken(String secret, String issuer, String subject,
                                    Long uid, String role, Date iat, Date exp) {
        var builder = Jwts.builder();
        if (issuer != null) builder.issuer(issuer);
        if (subject != null) builder.subject(subject);
        if (uid != null) builder.claim("uid", uid);
        if (role != null) builder.claim("role", role);
        if (iat != null) builder.issuedAt(iat);
        if (exp != null) builder.expiration(exp);
        return builder.signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();
    }

    @Test
    void validaTokensConRolesPermitidos() {
        Date now = new Date();
        Date exp = new Date(now.getTime() + 60_000);

        assertThat(validator.parseAndValidate(signToken(SECRET, ISSUER, "medico1", 10L, "MEDICO", now, exp)))
                .isEqualTo(new JwtPrincipal(10L, "medico1", "MEDICO"));
        assertThat(validator.parseAndValidate(signToken(SECRET, ISSUER, "enf1", 11L, "ENFERMERO", now, exp)))
                .isEqualTo(new JwtPrincipal(11L, "enf1", "ENFERMERO"));
        assertThat(validator.parseAndValidate(signToken(SECRET, ISSUER, "pac1", 12L, "PACIENTE", now, exp)))
                .isEqualTo(new JwtPrincipal(12L, "pac1", "PACIENTE"));
    }

    @Test
    void rechazaRolesDesconocidos() {
        Date now = new Date();
        Date exp = new Date(now.getTime() + 60_000);

        String admin = signToken(SECRET, ISSUER, "u1", 1L, "ADMIN", now, exp);
        String legacy = signToken(SECRET, ISSUER, "u2", 2L, "PROFESIONAL", now, exp);

        assertThatThrownBy(() -> validator.parseAndValidate(admin)).isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> validator.parseAndValidate(legacy)).isInstanceOf(JwtException.class);
    }

    @Test
    void rechazaFirmaManipulada() {
        Date now = new Date();
        String token = signToken(SECRET, ISSUER, "med1", 1L, "MEDICO", now, new Date(now.getTime() + 60_000));
        String[] parts = token.split("\\.");
        char first = parts[2].charAt(0);
        String tampered = parts[0] + "." + parts[1] + "." + (first == 'A' ? 'B' : 'A') + parts[2].substring(1);

        assertThatThrownBy(() -> validator.parseAndValidate(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void rechazaTokenFirmadoConOtraClave() {
        Date now = new Date();
        String otherSecret = "otra-clave-distinta-de-al-menos-32-bytes-de-longitud!!";
        String token = signToken(otherSecret, ISSUER, "med1", 1L, "MEDICO", now, new Date(now.getTime() + 60_000));

        assertThatThrownBy(() -> validator.parseAndValidate(token)).isInstanceOf(SignatureException.class);
    }

    @Test
    void rechazaTokenExpirado() {
        Date pastIat = new Date(System.currentTimeMillis() - 120_000);
        Date pastExp = new Date(System.currentTimeMillis() - 60_000);
        String expired = signToken(SECRET, ISSUER, "med1", 1L, "MEDICO", pastIat, pastExp);

        assertThatThrownBy(() -> validator.parseAndValidate(expired)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void rechazaTokenSinClaimsObligatorios() {
        Date now = new Date();
        Date exp = new Date(now.getTime() + 60_000);

        String sinExp = signToken(SECRET, ISSUER, "med1", 1L, "MEDICO", now, null);
        String sinIat = signToken(SECRET, ISSUER, "med1", 1L, "MEDICO", null, exp);
        String sinUid = signToken(SECRET, ISSUER, "med1", null, "MEDICO", now, exp);

        assertThatThrownBy(() -> validator.parseAndValidate(sinExp)).isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> validator.parseAndValidate(sinIat)).isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> validator.parseAndValidate(sinUid)).isInstanceOf(JwtException.class);
    }

    @Test
    void rechazaIssuerDistinto() {
        Date now = new Date();
        String token = signToken(SECRET, "otro-servicio", "med1", 1L, "MEDICO", now, new Date(now.getTime() + 60_000));

        assertThatThrownBy(() -> validator.parseAndValidate(token)).isInstanceOf(IncorrectClaimException.class);
    }

    @Test
    void fallaConConfiguracionInvalida() {
        assertThatThrownBy(() -> new JwtValidatorService(props("demasiado-corta", ISSUER)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
        assertThatThrownBy(() -> new JwtValidatorService(props("   ", ISSUER)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtValidatorService(props(SECRET, "  ")))
                .isInstanceOf(IllegalStateException.class);
    }
}
