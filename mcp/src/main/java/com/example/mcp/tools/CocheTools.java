package com.example.mcp.tools;

import com.example.mcp.gateway.GatewayClient;
import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class CocheTools {

    private final GatewayClient gateway;

    public CocheTools(GatewayClient gateway) {
        this.gateway = gateway;
    }

    @McpTool(
            name = "listar_mis_coches",
            title = "Listar mis coches",
            description = """
                    Devuelve las matriculas registradas en el parking por el profesional autenticado (no las de otros).
                    Solo MEDICO o ENFERMERO; 404 si la cuenta no esta vinculada a un profesional.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Coche> listarMisCoches(McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/profesional/coche");
    }

    @McpTool(
            name = "registrar_mi_coche",
            title = "Registrar mi coche",
            description = """
                    Registra una matricula en el parking a nombre del profesional autenticado. Solo MEDICO o ENFERMERO.
                    Cupo maximo: 2 coches un medico, 1 un enfermero (409 si ya lo alcanzo; consulta listar_mis_coches).
                    La matricula se guarda en mayusculas y sin espacios en los extremos; 409 si ya esta registrada.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = false,
                    idempotentHint = false,
                    openWorldHint = false))
    public Coche registrarMiCoche(
            @McpToolParam(description = "Matricula del coche, obligatoria, maximo 20 caracteres, p. ej. '1234ABC'")
            String matricula,
            McpTransportContext context) {
        return gateway.post(context, new CreateCocheRequest(matricula),
                new ParameterizedTypeReference<>() {}, "/api/v1/clinica/profesional/coche");
    }

    @McpTool(
            name = "eliminar_mi_coche",
            title = "Eliminar mi coche",
            description = """
                    Da de baja de forma irreversible una matricula del profesional autenticado en el parking;
                    confirma con el usuario antes de llamarla. Solo MEDICO o ENFERMERO.
                    404 si esa matricula no es suya (consulta antes listar_mis_coches).""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = true,
                    idempotentHint = true,
                    openWorldHint = false))
    public String eliminarMiCoche(
            @McpToolParam(description = "Matricula a eliminar, tal como aparece en listar_mis_coches, p. ej. '1234ABC'")
            String matricula,
            McpTransportContext context) {
        gateway.delete(context, "/api/v1/clinica/profesional/coche/{matricula}", matricula);
        return "Coche " + matricula + " eliminado.";
    }

    @McpTool(
            name = "listar_mis_coches_dentro",
            title = "Mis coches dentro del parking",
            description = """
                    Devuelve las estancias abiertas (coches que siguen dentro del parking ahora) del profesional autenticado.
                    Para estancias pasadas usa listar_historial_mis_coches. Solo MEDICO o ENFERMERO.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Estancia> listarMisCochesDentro(McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/profesional/coche/dentro");
    }

    @McpTool(
            name = "listar_historial_mis_coches",
            title = "Historial de mis coches",
            description = """
                    Devuelve todas las estancias en el parking de los coches del profesional autenticado, incluidas las abiertas
                    (horaSalida nula). Para ver solo los que estan dentro ahora usa listar_mis_coches_dentro. Solo MEDICO o ENFERMERO.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Estancia> listarHistorialMisCoches(McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/profesional/coche/historial");
    }

    private record CreateCocheRequest(String matricula) {}

    public record Coche(Long id, String matricula, Long profesionalId) {}

    public record Estancia(Long id, String matricula, LocalDateTime horaLlegada, LocalDateTime horaSalida) {}
}
