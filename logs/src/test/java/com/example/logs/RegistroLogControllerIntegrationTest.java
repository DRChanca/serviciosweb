package com.example.logs;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RegistroLogControllerIntegrationTest {

    private static final String API_KEY = "test-logs-api-key";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void rechazaPeticionesSinApiKey() throws Exception {
        mockMvc.perform(get("/logs")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/logs").header("X-API-Key", "otra")).andExpect(status().isUnauthorized());
    }

    @Test
    void guardaYFiltraPorCorrelationId() throws Exception {
        registrar("clinica", "abc-1", "POST", "/clinica/cita", 201);
        registrar("api-gateway", "abc-1", "POST", "/api/v1/clinica/cita", 201);
        registrar("garaje", "otro-2", "GET", "/parking/estancia/dentro", 200);

        mockMvc.perform(get("/logs").param("correlationId", "abc-1").header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].fecha").exists());

        mockMvc.perform(get("/logs").param("servicio", "garaje").header("X-API-Key", API_KEY))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].ruta").value("/parking/estancia/dentro"));
    }

    @Test
    void validaElCuerpo() throws Exception {
        mockMvc.perform(post("/logs").header("X-API-Key", API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"servicio\":\"clinica\"}"))
                .andExpect(status().isBadRequest());
    }

    private void registrar(String servicio, String correlationId, String metodo, String ruta, int estado)
            throws Exception {
        String body = """
                {"servicio":"%s","correlationId":"%s","metodo":"%s","ruta":"%s","estado":%d,"duracionMs":12,
                 "usuario":"medico1","rol":"MEDICO"}
                """.formatted(servicio, correlationId, metodo, ruta, estado);
        mockMvc.perform(post("/logs").header("X-API-Key", API_KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
    }
}
