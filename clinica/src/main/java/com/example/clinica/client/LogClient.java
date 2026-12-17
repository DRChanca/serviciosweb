package com.example.clinica.client;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Component
public class LogClient {

    private static final Logger log = LoggerFactory.getLogger(LogClient.class);
    private static final int MAX_PENDIENTES = 500;

    private final String servicio;
    private final RestClient rest;
    private final ExecutorService executor;
    private volatile boolean caido;

    public LogClient(@Value("${spring.application.name}") String servicio,
                     @Value("${app.logs.base-url:http://localhost:8084}") String baseUrl,
                     @Value("${app.logs.api-key:}") String apiKey,
                     @Value("${app.logs.enabled:true}") boolean enabled) {
        this.servicio = servicio;
        if (!enabled || apiKey.isBlank()) {
            log.info("Envío al servicio de logs desactivado (app.logs.enabled=false o falta LOGS_API_KEY)");
            this.rest = null;
            this.executor = null;
            return;
        }
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(1));
        factory.setReadTimeout(Duration.ofSeconds(2));
        this.rest = RestClient.builder()
                .requestFactory(factory)
                .baseUrl(baseUrl.trim())
                .defaultHeader("X-API-Key", apiKey.trim())
                .build();
        // Un hilo y cola acotada: si el servicio de logs va lento o está caído se descartan
        // registros en vez de retener peticiones o acumular memoria.
        this.executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(MAX_PENDIENTES),
                r -> {
                    Thread t = new Thread(r, "log-client");
                    t.setDaemon(true);
                    return t;
                },
                new ThreadPoolExecutor.DiscardPolicy());
    }

    public void registrar(String correlationId, String metodo, String ruta, int estado, long duracionMs,
                          String usuario, String rol) {
        if (rest == null) {
            return;
        }
        Registro registro = new Registro(Instant.now(), servicio, correlationId, metodo, ruta, estado,
                duracionMs, usuario, rol);
        executor.execute(() -> enviar(registro));
    }

    private void enviar(Registro registro) {
        try {
            rest.post().uri("/logs").body(registro).retrieve().toBodilessEntity();
            caido = false;
        } catch (RestClientException e) {
            if (!caido) {
                log.warn("No se pudo enviar el registro al servicio de logs: {}", e.getMessage());
            }
            caido = true;
        }
    }

    @PreDestroy
    void cerrar() {
        if (executor != null) {
            executor.shutdown();
        }
    }

    record Registro(Instant fecha, String servicio, String correlationId, String metodo, String ruta,
                    int estado, long duracionMs, String usuario, String rol) {
    }
}
