package com.example.clinica.client;

import com.example.clinica.dto.parking.EstanciaParkingResponse;
import com.example.clinica.dto.parking.MatriculaParkingResponse;
import com.example.clinica.exception.DuplicateResourceException;
import com.example.clinica.exception.ParkingServiceException;
import com.example.clinica.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ParkingClientTest {

    private static final String BASE = "http://parking.test";

    private MockRestServiceServer server;
    private ParkingClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(BASE)
                .defaultHeader("X-API-Key", "secret-key");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new ParkingClient(builder.build());
    }

    private static String apiError(int status, String error, String message) {
        return """
                {"timestamp":"2026-12-13T10:00:00Z","status":%d,"error":"%s","message":"%s","path":"/parking/matricula"}
                """.formatted(status, error, message);
    }

    // ---------- métodos ----------

    @Test
    void registrarMatriculaHacePostConBodyYCabecera() {
        server.expect(requestTo(BASE + "/parking/matricula"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-API-Key", "secret-key"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"matricula\":\"1234ABC\",\"profesionalId\":7}", true))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"id\":11,\"matricula\":\"1234ABC\",\"profesionalId\":7}"));

        MatriculaParkingResponse r = client.registrarMatricula(7L, "1234ABC");

        assertThat(r).isEqualTo(new MatriculaParkingResponse(11L, "1234ABC", 7L));
        server.verify();
    }

    @Test
    void obtenerMatriculasPorProfesionalDeserializaLista() {
        server.expect(requestTo(BASE + "/parking/matricula/profesional/7"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-API-Key", "secret-key"))
                .andRespond(withSuccess("""
                        [{"id":1,"matricula":"AAA111","profesionalId":7},
                         {"id":2,"matricula":"BBB222","profesionalId":7}]
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.obtenerMatriculasPorProfesional(7L)).containsExactly(
                new MatriculaParkingResponse(1L, "AAA111", 7L),
                new MatriculaParkingResponse(2L, "BBB222", 7L));
        server.verify();
    }

    @Test
    void obtenerMatriculasPorProfesionalListaVacia() {
        server.expect(requestTo(BASE + "/parking/matricula/profesional/7"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThat(client.obtenerMatriculasPorProfesional(7L)).isEmpty();
        server.verify();
    }

    @Test
    void obtenerMatriculasPorProfesionalSinCuerpoDevuelveListaVacia() {
        server.expect(requestTo(BASE + "/parking/matricula/profesional/7"))
                .andRespond(withSuccess());

        assertThat(client.obtenerMatriculasPorProfesional(7L)).isNotNull().isEmpty();
        server.verify();
    }

    @Test
    void contarMatriculasPorProfesionalDevuelveCount() {
        server.expect(requestTo(BASE + "/parking/matricula/profesional/7/count"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-API-Key", "secret-key"))
                .andRespond(withSuccess("{\"profesionalId\":7,\"count\":2}", MediaType.APPLICATION_JSON));

        assertThat(client.contarMatriculasPorProfesional(7L)).isEqualTo(2L);
        server.verify();
    }

    @Test
    void contarMatriculasSinCuerpoLanzaParkingServiceException() {
        server.expect(requestTo(BASE + "/parking/matricula/profesional/7/count"))
                .andRespond(withSuccess());

        assertThatThrownBy(() -> client.contarMatriculasPorProfesional(7L))
                .isInstanceOf(ParkingServiceException.class);
        server.verify();
    }

    @Test
    void eliminarMatriculaHaceDelete() {
        server.expect(requestTo(BASE + "/parking/matricula/11"))
                .andExpect(method(HttpMethod.DELETE))
                .andExpect(header("X-API-Key", "secret-key"))
                .andRespond(withNoContent());

        client.eliminarMatricula(11L);
        server.verify();
    }

    @Test
    void obtenerHistorialPorProfesionalDeserializaFechas() {
        server.expect(requestTo(BASE + "/parking/estancia/historial/7"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-API-Key", "secret-key"))
                .andRespond(withSuccess("""
                        [{"id":1,"matricula":"AAA111","horaLlegada":"2026-12-01T08:30:00","horaSalida":"2026-12-01T17:45:10"},
                         {"id":2,"matricula":"AAA111","horaLlegada":"2026-12-02T09:00:00","horaSalida":null}]
                        """, MediaType.APPLICATION_JSON));

        List<EstanciaParkingResponse> r = client.obtenerHistorialPorProfesional(7L);

        assertThat(r).containsExactly(
                new EstanciaParkingResponse(1L, "AAA111",
                        LocalDateTime.of(2026, 12, 1, 8, 30), LocalDateTime.of(2026, 12, 1, 17, 45, 10)),
                new EstanciaParkingResponse(2L, "AAA111", LocalDateTime.of(2026, 12, 2, 9, 0), null));
        assertThat(r.get(1).horaSalida()).isNull();
        server.verify();
    }

    @Test
    void obtenerHistorialListaVacia() {
        server.expect(requestTo(BASE + "/parking/estancia/historial/7"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThat(client.obtenerHistorialPorProfesional(7L)).isEmpty();
        server.verify();
    }

    @Test
    void obtenerCochesDentroPorProfesionalSinHoraSalida() {
        server.expect(requestTo(BASE + "/parking/estancia/dentro/7"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-API-Key", "secret-key"))
                .andRespond(withSuccess("""
                        [{"id":5,"matricula":"BBB222","horaLlegada":"2026-12-13T07:15:00"}]
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.obtenerCochesDentroPorProfesional(7L)).containsExactly(
                new EstanciaParkingResponse(5L, "BBB222", LocalDateTime.of(2026, 12, 13, 7, 15), null));
        server.verify();
    }

    @Test
    void obtenerCochesDentroListaVacia() {
        server.expect(requestTo(BASE + "/parking/estancia/dentro/7"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThat(client.obtenerCochesDentroPorProfesional(7L)).isEmpty();
        server.verify();
    }

    // ---------- traducción de errores ----------

    @Test
    void error400ConApiErrorLanzaIllegalArgumentConMensajeRemoto() {
        server.expect(requestTo(BASE + "/parking/matricula"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                        .body(apiError(400, "Bad Request", "La matrícula no es válida")));

        assertThatThrownBy(() -> client.registrarMatricula(7L, "x"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("La matrícula no es válida");
    }

    @Test
    void error400SinJsonLanzaIllegalArgumentConMensajeGenerico() {
        server.expect(requestTo(BASE + "/parking/matricula"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.TEXT_PLAIN).body("oops <html>"));

        assertThatThrownBy(() -> client.registrarMatricula(7L, "x"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("parking");
    }

    @Test
    void error404ConApiErrorLanzaResourceNotFound() {
        server.expect(requestTo(BASE + "/parking/matricula/99"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                        .body(apiError(404, "Not Found", "No existe la matrícula con id 99")));

        assertThatThrownBy(() -> client.eliminarMatricula(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("No existe la matrícula con id 99");
    }

    @Test
    void error404SinJsonLanzaResourceNotFound() {
        server.expect(requestTo(BASE + "/parking/matricula/99"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> client.eliminarMatricula(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("parking");
    }

    @Test
    void error409ConApiErrorLanzaDuplicateResource() {
        server.expect(requestTo(BASE + "/parking/matricula"))
                .andRespond(withStatus(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_JSON)
                        .body(apiError(409, "Conflict", "Ya existe la matrícula 1234ABC")));

        assertThatThrownBy(() -> client.registrarMatricula(7L, "1234ABC"))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("Ya existe la matrícula 1234ABC");
    }

    @Test
    void error409SinJsonLanzaDuplicateResource() {
        server.expect(requestTo(BASE + "/parking/matricula"))
                .andRespond(withStatus(HttpStatus.CONFLICT).contentType(MediaType.TEXT_PLAIN).body("conflict"));

        assertThatThrownBy(() -> client.registrarMatricula(7L, "1234ABC"))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("parking");
    }

    @Test
    void error401LanzaParkingServiceException() {
        server.expect(requestTo(BASE + "/parking/matricula/profesional/7"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).contentType(MediaType.APPLICATION_JSON)
                        .body(apiError(401, "Unauthorized", "API key inválida")));

        assertThatThrownBy(() -> client.obtenerMatriculasPorProfesional(7L))
                .isInstanceOf(ParkingServiceException.class)
                .hasMessageContaining("401")
                .hasCauseInstanceOf(org.springframework.web.client.RestClientResponseException.class);
    }

    @Test
    void error403LanzaParkingServiceException() {
        server.expect(requestTo(BASE + "/parking/estancia/historial/7"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> client.obtenerHistorialPorProfesional(7L))
                .isInstanceOf(ParkingServiceException.class)
                .hasMessageContaining("403")
                .hasCauseInstanceOf(org.springframework.web.client.RestClientResponseException.class);
    }

    @Test
    void error500LanzaParkingServiceException() {
        server.expect(requestTo(BASE + "/parking/estancia/dentro/7"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR).contentType(MediaType.APPLICATION_JSON)
                        .body(apiError(500, "Internal Server Error", "boom")));

        assertThatThrownBy(() -> client.obtenerCochesDentroPorProfesional(7L))
                .isInstanceOf(ParkingServiceException.class)
                .hasMessageContaining("500")
                .hasCauseInstanceOf(org.springframework.web.client.RestClientResponseException.class);
    }

    @Test
    void falloDeRedLanzaParkingServiceExceptionConCausaResourceAccess() {
        server.expect(requestTo(BASE + "/parking/matricula/profesional/7/count"))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        assertThatThrownBy(() -> client.contarMatriculasPorProfesional(7L))
                .isInstanceOf(ParkingServiceException.class)
                .hasCauseInstanceOf(ResourceAccessException.class);
    }

    @Test
    void falloDeConexionEnDeleteLanzaParkingServiceException() {
        server.expect(requestTo(BASE + "/parking/matricula/11"))
                .andRespond(withException(new IOException("Connection refused")));

        assertThatThrownBy(() -> client.eliminarMatricula(11L))
                .isInstanceOf(ParkingServiceException.class)
                .hasCauseInstanceOf(ResourceAccessException.class);
    }
}
