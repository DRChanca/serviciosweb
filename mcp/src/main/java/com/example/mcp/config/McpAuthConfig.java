package com.example.mcp.config;

import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStreamableServerTransportProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;

import java.util.Map;

@Configuration
public class McpAuthConfig {

    public static final String AUTHORIZATION = "authorization";

    // Spring AI inyecta este contexto en las herramientas, fuera de su esquema de argumentos.
    @Bean
    McpServerCustomizer<WebMvcStreamableServerTransportProvider.Builder> authorizationExtractor() {
        return builder -> builder.contextExtractor(request -> {
            String header = request.headers().firstHeader(HttpHeaders.AUTHORIZATION);
            return McpTransportContext.create(
                    header == null ? Map.of() : Map.of(AUTHORIZATION, header));
        });
    }
}
