package com.example.clinica.client;

import com.example.clinica.security.RequestLogFilter;
import org.slf4j.MDC;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
@EnableConfigurationProperties(ParkingProperties.class)
public class ParkingClientConfig {

    @Bean("parkingRestClient")
    public RestClient parkingRestClient(ParkingProperties properties) {
        if (properties.getBaseUrl() == null || properties.getBaseUrl().isBlank()) {
            throw new IllegalStateException("Falta la propiedad app.parking.base-url (PARKING_SERVICE_URL)");
        }
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            throw new IllegalStateException("Falta la propiedad app.parking.api-key (PARKING_API_KEY)");
        }
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder()
                .requestFactory(factory)
                .baseUrl(properties.getBaseUrl().trim())
                .defaultHeader("X-API-Key", properties.getApiKey().trim())
                .requestInterceptor((request, body, execution) -> {
                    String correlationId = MDC.get(RequestLogFilter.MDC_KEY);
                    if (correlationId != null) {
                        request.getHeaders().set(RequestLogFilter.CORRELATION_HEADER, correlationId);
                    }
                    return execution.execute(request, body);
                })
                .build();
    }
}
