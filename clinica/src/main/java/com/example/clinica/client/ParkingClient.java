package com.example.clinica.client;

import com.example.clinica.dto.parking.EstanciaParkingResponse;
import com.example.clinica.dto.parking.MatriculaParkingResponse;
import com.example.clinica.exception.DuplicateResourceException;
import com.example.clinica.exception.ParkingServiceException;
import com.example.clinica.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.function.Supplier;

/**
 * Cliente HTTP del servicio de parking (Garaje). Envía la cabecera {@code X-API-Key} (configurada en el
 * {@link RestClient} {@code parkingRestClient}) y traduce los errores remotos a excepciones de la clínica:
 * 400 → {@link IllegalArgumentException}, 404 → {@link ResourceNotFoundException},
 * 409 → {@link DuplicateResourceException}, resto (401, 403, 5xx, red) → {@link ParkingServiceException}.
 */
@Component
public class ParkingClient {

    private static final ParameterizedTypeReference<List<MatriculaParkingResponse>> MATRICULAS =
            new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<List<EstanciaParkingResponse>> ESTANCIAS =
            new ParameterizedTypeReference<>() {};
    private static final ObjectMapper ERROR_MAPPER = JsonMapper.builder().build();

    private final RestClient restClient;

    public ParkingClient(@Qualifier("parkingRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    private record CreateMatriculaRequest(String matricula, Long profesionalId) {
    }

    private record ProfesionalCountResponse(Long profesionalId, long count) {
    }


    public MatriculaParkingResponse registrarMatricula(Long profesionalId, String matricula) {
        return call(() -> restClient.post()
                .uri("/parking/matricula")
                .body(new CreateMatriculaRequest(matricula, profesionalId))
                .retrieve()
                .body(MatriculaParkingResponse.class));
    }

    public List<MatriculaParkingResponse> obtenerMatriculasPorProfesional(Long profesionalId) {
        return orEmpty(call(() -> restClient.get()
                .uri("/parking/matricula/profesional/{profesionalId}", profesionalId)
                .retrieve()
                .body(MATRICULAS)));
    }

    public long contarMatriculasPorProfesional(Long profesionalId) {
        ProfesionalCountResponse response = call(() -> restClient.get()
                .uri("/parking/matricula/profesional/{profesionalId}/count", profesionalId)
                .retrieve()
                .body(ProfesionalCountResponse.class));
        if (response == null) {
            throw new ParkingServiceException(
                    "El servicio de parking no devolvió el número de matrículas del profesional " + profesionalId);
        }
        return response.count();
    }

    public void eliminarMatricula(Long matriculaId) {
        call(() -> restClient.delete()
                .uri("/parking/matricula/{matriculaId}", matriculaId)
                .retrieve()
                .toBodilessEntity());
    }

    // ---------- /parking/estancia ----------

    public List<EstanciaParkingResponse> obtenerHistorialPorProfesional(Long profesionalId) {
        return orEmpty(call(() -> restClient.get()
                .uri("/parking/estancia/historial/{profesionalId}", profesionalId)
                .retrieve()
                .body(ESTANCIAS)));
    }

    public List<EstanciaParkingResponse> obtenerCochesDentroPorProfesional(Long profesionalId) {
        return orEmpty(call(() -> restClient.get()
                .uri("/parking/estancia/dentro/{profesionalId}", profesionalId)
                .retrieve()
                .body(ESTANCIAS)));
    }

    // ---------- traducción de errores ----------

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientResponseException ex) {
            throw translate(ex);
        } catch (RestClientException ex) {
            // ResourceAccessException (red/timeout) y fallos de conversión de la respuesta
            throw new ParkingServiceException("No se pudo comunicar con el servicio de parking", ex);
        }
    }

    private static RuntimeException translate(RestClientResponseException ex) {
        int status = ex.getStatusCode().value();
        String remoteMessage = extractMessage(ex);
        if (status == HttpStatus.BAD_REQUEST.value()) {
            return new IllegalArgumentException(
                    remoteMessage != null ? remoteMessage : "Petición rechazada por el servicio de parking");
        }
        if (status == HttpStatus.NOT_FOUND.value()) {
            return new ResourceNotFoundException(
                    remoteMessage != null ? remoteMessage : "Recurso no encontrado en el servicio de parking");
        }
        if (status == HttpStatus.CONFLICT.value()) {
            return new DuplicateResourceException(
                    remoteMessage != null ? remoteMessage : "Conflicto con un recurso existente en el servicio de parking");
        }
        return new ParkingServiceException(
                "Error del servicio de parking (HTTP " + status + ")", ex);
    }

    /** Extrae {@code message} del cuerpo {@code ApiError} de Garaje; {@code null} si no es JSON válido. */
    private static String extractMessage(RestClientResponseException ex) {
        String body = ex.getResponseBodyAsString();
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonNode node = ERROR_MAPPER.readTree(body);
            JsonNode message = node == null ? null : node.get("message");
            if (message == null || !message.isString()) {
                return null;
            }
            String text = message.asString();
            return text.isBlank() ? null : text;
        } catch (RuntimeException parseError) {
            return null;
        }
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }
}
