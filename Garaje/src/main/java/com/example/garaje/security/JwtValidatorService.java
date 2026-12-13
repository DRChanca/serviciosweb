package com.example.garaje.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Validación local de JWT HS256 emitidos por {@code clinica-service}, usando el mismo
 * {@code JWT_SECRET} e {@code issuer} compartidos.
 */
@Service
public class JwtValidatorService {

    public static final String CLAIM_USER_ID = "uid";
    public static final String CLAIM_ROLE = "role";
    private static final int MIN_SECRET_BYTES = 32;
    private static final Set<String> ALLOWED_ROLES = Set.of("PACIENTE", "MEDICO", "ENFERMERO");

    private final SecretKey key;
    private final String issuer;

    public JwtValidatorService(JwtProperties properties) {
        String secret = properties.getSecret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("app.jwt.secret (JWT_SECRET) no está configurado");
        }
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "app.jwt.secret (JWT_SECRET) debe tener al menos " + MIN_SECRET_BYTES + " bytes para HS256");
        }
        if (properties.getIssuer() == null || properties.getIssuer().isBlank()) {
            throw new IllegalStateException("app.jwt.issuer no está configurado");
        }
        this.key = Keys.hmacShaKeyFor(secretBytes);
        this.issuer = properties.getIssuer();
    }

    /**
     * Verifica firma HS256, expiración, issuer y claims obligatorios.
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
        if (!ALLOWED_ROLES.contains(role)) {
            throw new JwtException("Rol desconocido en el token");
        }
        return new JwtPrincipal(uid.longValue(), username, role);
    }
}
