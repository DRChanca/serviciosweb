package com.example.clinica.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI: http://localhost:8081/swagger-ui.html
 * Para probar endpoints protegidos: POST /clinica/auth/login, copiar el token y pulsar "Authorize".
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    @Bean
    OpenAPI clinicaOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Clinica API")
                        .version("v1")
                        .description("Pacientes, profesionales, citas, tratamientos, nominas y coches del personal. "
                                + "Desde fuera se accede a traves de la API Gateway con el prefijo /api/v1."))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
