package com.example.clinica.security;

import com.example.clinica.model.Rol;
import com.example.clinica.model.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Emisión y validación de JWT HS256 stateless. Cualquier microservicio que comparta
 * {@code JWT_SECRET} e {@code issuer} puede validar el token localmente.
 */
@Service
public class JwtService {

    public static final String CLAIM_USER_ID = "uid";
    public static final String CLAIM_ROLE = "role";
    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey key;
    private final long expirationMs;
    private final String issuer;

    public JwtService(JwtProperties properties) {
        String secret = properties.getSecret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("app.jwt.secret (JWT_SECRET) no está configurado");
        }
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "app.jwt.secret (JWT_SECRET) debe tener al menos " + MIN_SECRET_BYTES + " bytes para HS256");
        }
        if (properties.getExpirationMs() <= 0) {
            throw new IllegalStateException("app.jwt.expiration-ms debe ser positivo");
        }
        if (properties.getIssuer() == null || properties.getIssuer().isBlank()) {
            throw new IllegalStateException("app.jwt.issuer no está configurado");
        }
        this.key = Keys.hmacShaKeyFor(secretBytes);
        this.expirationMs = properties.getExpirationMs();
        this.issuer = properties.getIssuer();
    }

    public String generateToken(Usuario usuario) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .issuer(issuer)
                .subject(usuario.getUsername())
                .claim(CLAIM_USER_ID, usuario.getId())
                .claim(CLAIM_ROLE, usuario.getRol().name())
                .issuedAt(new Date(now))
                .expiration(new Date(now + expirationMs))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * Verifica firma, expiración e issuer.
     *
     * @throws JwtException si el token no es válido
     */
    public JwtPrincipal parseAndValidate(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        String username = claims.getSubject();
        Number uid = claims.get(CLAIM_USER_ID, Number.class);
        String role = claims.get(CLAIM_ROLE, String.class);
        if (username == null || username.isBlank() || uid == null || role == null
                || claims.getIssuedAt() == null || claims.getExpiration() == null) {
            throw new JwtException("Token sin los claims obligatorios");
        }
        Rol rol;
        try {
            rol = Rol.valueOf(role);
        } catch (IllegalArgumentException ex) {
            throw new JwtException("Rol desconocido en el token");
        }
        return new JwtPrincipal(uid.longValue(), username, rol);
    }

    public long getExpirationSeconds() {
        return expirationMs / 1000;
    }
}
