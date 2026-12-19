package com.example.garaje.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI: http://localhost:8082/docs/parking/swagger-ui.html (en Docker: http://servidor:8080/docs/parking/swagger-ui.html)
 * Acepta un JWT de la clinica (MEDICO/ENFERMERO) o la X-API-Key interna; basta con rellenar uno en "Authorize".
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";
    private static final String API_KEY = "apiKey";

    @Bean
    OpenAPI parkingOpenApi() {
        return new OpenAPI()
                .servers(List.of(
                        new Server().url("/api/v1").description("A traves de la API Gateway"),
                        new Server().url("/").description("Directo al servicio (solo en local)")))
                .info(new Info()
                        .title("Parking API")
                        .version("v1")
                        .description("Matriculas registradas y estancias del parking de la clinica. "
                                + "Desde fuera solo se exponen, via API Gateway, las operaciones de la barrera."))
                .components(new Components()
                        .addSecuritySchemes(BEARER, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT"))
                        .addSecuritySchemes(API_KEY, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-API-Key")))
                // Dos requisitos separados = OR: vale cualquiera de los dos.
                .addSecurityItem(new SecurityRequirement().addList(BEARER))
                .addSecurityItem(new SecurityRequirement().addList(API_KEY));
    }
}
