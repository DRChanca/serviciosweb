package com.example.mcp.config;

import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStreamableServerTransportProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class McpAuthConfig {

    public static final String AUTHORIZATION = "authorization";
    public static final String SESSION_ID = "sessionId";

    // Spring AI inyecta este contexto en las herramientas, fuera de su esquema de argumentos.
    @Bean
    McpServerCustomizer<WebMvcStreamableServerTransportProvider.Builder> authorizationExtractor() {
        return builder -> builder.contextExtractor(request -> {
            Map<String, Object> context = new HashMap<>();
            String header = request.headers().firstHeader(HttpHeaders.AUTHORIZATION);
            if (header != null) {
                context.put(AUTHORIZATION, header);
            }
            // Identifica la conversacion: sirve para guardar el JWT de iniciar_sesion.
            String sessionId = request.headers().firstHeader("Mcp-Session-Id");
            if (sessionId != null) {
                context.put(SESSION_ID, sessionId);
            }
            return McpTransportContext.create(context);
        });
    }
}
