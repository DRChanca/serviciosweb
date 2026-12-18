package com.example.mcp.gateway;

import com.example.mcp.config.McpAuthConfig;
import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.util.StringJoiner;
import java.util.function.Function;

@Component
public class GatewayClient {

    private static final JsonMapper ERROR_MAPPER = JsonMapper.builder().build();

    private final RestClient rest;
    private final SessionTokens sessionTokens;

    public GatewayClient(RestClient gatewayRestClient, SessionTokens sessionTokens) {
        this.rest = gatewayRestClient;
        this.sessionTokens = sessionTokens;
    }

    // Para el login: es la unica llamada que no lleva cabecera Authorization.
    public <T> T postSinAutenticar(Object body, ParameterizedTypeReference<T> type, String uri) {
        return send(null, HttpMethod.POST, b -> b.path(uri).build(), body, type);
    }

    public <T> T get(McpTransportContext ctx, ParameterizedTypeReference<T> type, String uri, Object... vars) {
        return call(ctx, HttpMethod.GET, b -> b.path(uri).build(vars), null, type);
    }

    public <T> T get(McpTransportContext ctx, ParameterizedTypeReference<T> type, Function<UriBuilder, URI> uri) {
        return call(ctx, HttpMethod.GET, uri, null, type);
    }

    public <T> T post(McpTransportContext ctx, Object body, ParameterizedTypeReference<T> type,
                      String uri, Object... vars) {
        return call(ctx, HttpMethod.POST, b -> b.path(uri).build(vars), body, type);
    }

    public <T> T put(McpTransportContext ctx, Object body, ParameterizedTypeReference<T> type,
                     String uri, Object... vars) {
        return call(ctx, HttpMethod.PUT, b -> b.path(uri).build(vars), body, type);
    }

    public void delete(McpTransportContext ctx, String uri, Object... vars) {
        call(ctx, HttpMethod.DELETE, b -> b.path(uri).build(vars), null, null);
    }

    private <T> T call(McpTransportContext ctx, HttpMethod method, Function<UriBuilder, URI> uri,
                       Object body, ParameterizedTypeReference<T> type) {
        return send(authorization(ctx), method, uri, body, type);
    }

    private <T> T send(String authorization, HttpMethod method, Function<UriBuilder, URI> uri,
                       Object body, ParameterizedTypeReference<T> type) {
        try {
            RestClient.RequestBodySpec spec = rest.method(method).uri(uri);
            if (authorization != null) {
                spec.header(HttpHeaders.AUTHORIZATION, authorization);
            }
            if (body != null) {
                spec.body(body);
            }
            RestClient.ResponseSpec response = spec.retrieve();
            if (type == null) {
                response.toBodilessEntity();
                return null;
            }
            T result = response.body(type);
            if (result == null) {
                throw new IllegalStateException("La API Gateway devolvió una respuesta vacía.");
            }
            return result;
        } catch (RestClientResponseException e) {
            throw new IllegalStateException(errorMessage(e));
        } catch (ResourceAccessException e) {
            throw new IllegalStateException("No se pudo completar la comunicación con la API Gateway.", e);
        } catch (RestClientException e) {
            throw new IllegalStateException("No se pudo procesar la respuesta de la API Gateway.", e);
        }
    }

    private static String errorMessage(RestClientResponseException error) {
        String status = "La API Gateway respondió con HTTP " + error.getStatusCode().value();
        JsonNode body;
        try {
            body = ERROR_MAPPER.readTree(error.getResponseBodyAsString());
        } catch (JacksonException e) {
            return status;
        }
        if (body == null) {
            return status;
        }

        StringJoiner details = new StringJoiner("; ");
        JsonNode message = body.path("message");
        if (message.isString() && !message.asString().isBlank()) {
            details.add(message.asString());
        }
        for (var field : body.path("fieldErrors").properties()) {
            if (field.getValue().isString()) {
                details.add(field.getKey() + ": " + field.getValue().asString());
            }
        }
        return details.length() == 0 ? status : status + ": " + details;
    }

    // Manda la cabecera Authorization del cliente MCP; si no la hay, el JWT de iniciar_sesion.
    private String authorization(McpTransportContext ctx) {
        Object header = ctx == null ? null : ctx.get(McpAuthConfig.AUTHORIZATION);
        if (header != null) {
            return header.toString();
        }
        Object sessionId = ctx == null ? null : ctx.get(McpAuthConfig.SESSION_ID);
        String token = sessionId == null ? null : sessionTokens.find(sessionId.toString());
        if (token == null) {
            throw new IllegalStateException(
                    "No hay sesión iniciada o ha caducado: usa la herramienta iniciar_sesion.");
        }
        return token;
    }
}
