package com.example.mcp.gateway;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// JWT obtenidos con la herramienta iniciar_sesion, uno por sesion MCP. Solo en memoria:
// se pierden al reiniciar el servidor y caducan a la vez que el propio JWT.
@Component
public class SessionTokens {

    private record Entry(String authorization, Instant expiresAt) {}

    private final Map<String, Entry> tokens = new ConcurrentHashMap<>();

    public void save(String sessionId, String accessToken, long expiresInSeconds) {
        Instant now = Instant.now();
        tokens.values().removeIf(e -> e.expiresAt().isBefore(now));
        tokens.put(sessionId, new Entry("Bearer " + accessToken, now.plusSeconds(expiresInSeconds)));
    }

    public String find(String sessionId) {
        Entry entry = tokens.get(sessionId);
        if (entry == null) {
            return null;
        }
        if (entry.expiresAt().isBefore(Instant.now())) {
            tokens.remove(sessionId);
            return null;
        }
        return entry.authorization();
    }

    public boolean remove(String sessionId) {
        return tokens.remove(sessionId) != null;
    }
}
