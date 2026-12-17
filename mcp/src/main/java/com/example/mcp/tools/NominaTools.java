package com.example.mcp.tools;

import com.example.mcp.gateway.GatewayClient;
import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class NominaTools {

    private final GatewayClient gateway;

    public NominaTools(GatewayClient gateway) {
        this.gateway = gateway;
    }

    @McpTool(
            name = "listar_nominas",
            title = "Listar nominas",
            description = """
                    Lista nominas (datos salariales, sensibles). Con rol MEDICO devuelve las nominas de todos los
                    profesionales; con rol ENFERMERO devuelve solo las suyas. Para las nominas de un profesional
                    concreto usa listar_nominas_profesional.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Nomina> listarNominas(McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/nomina");
    }

    @McpTool(
            name = "obtener_nomina",
            title = "Obtener nomina",
            description = """
                    Devuelve una nomina por su id (dato salarial sensible). Un MEDICO puede ver cualquiera;
                    un ENFERMERO solo las suyas (si no es suya la clinica responde 403, exista o no).""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public Nomina obtenerNomina(
            @McpToolParam(description = "Id de la nomina") Long nominaId,
            McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/nomina/{id}", nominaId);
    }

    @McpTool(
            name = "listar_nominas_profesional",
            title = "Listar nominas de un profesional",
            description = """
                    Lista las nominas (datos salariales sensibles) de un profesional concreto; obten antes su
                    profesionalId con buscar_profesional. Un MEDICO puede consultar cualquier profesional;
                    un ENFERMERO solo su propio profesionalId.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Nomina> listarNominasProfesional(
            @McpToolParam(description = "Id del profesional (de buscar_profesional)") Long profesionalId,
            McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {},
                "/api/v1/clinica/nomina/profesional/{profesionalId}", profesionalId);
    }

    @McpTool(
            name = "crear_nomina",
            title = "Crear nomina",
            description = """
                    Crea una nomina con el importe mensual de un profesional. Solo MEDICO. Obten el profesionalId
                    con buscar_profesional; el importe no puede ser negativo y admite hasta 2 decimales.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = false,
                    idempotentHint = false,
                    openWorldHint = false))
    public Nomina crearNomina(
            @McpToolParam(description = "Importe mensual, >= 0 con hasta 2 decimales, p. ej. 2150.50")
            BigDecimal dineroAlMes,
            @McpToolParam(description = "Id del profesional (de buscar_profesional)") Long profesionalId,
            McpTransportContext context) {
        return gateway.post(context, new NominaRequest(dineroAlMes, profesionalId),
                new ParameterizedTypeReference<>() {}, "/api/v1/clinica/nomina");
    }

    @McpTool(
            name = "actualizar_nomina",
            title = "Actualizar nomina",
            description = """
                    Sustituye el importe mensual y el profesional de una nomina existente. Solo MEDICO.
                    Ambos campos son obligatorios: para cambiar solo el importe, consulta antes la nomina con
                    obtener_nomina y reenvia su profesionalId. Sobrescribe los datos anteriores; confirmalo con
                    el usuario antes.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = true,
                    idempotentHint = true,
                    openWorldHint = false))
    public Nomina actualizarNomina(
            @McpToolParam(description = "Id de la nomina a modificar") Long nominaId,
            @McpToolParam(description = "Nuevo importe mensual, >= 0 con hasta 2 decimales, p. ej. 2150.50")
            BigDecimal dineroAlMes,
            @McpToolParam(description = "Id del profesional al que pertenece la nomina") Long profesionalId,
            McpTransportContext context) {
        return gateway.put(context, new NominaRequest(dineroAlMes, profesionalId),
                new ParameterizedTypeReference<>() {}, "/api/v1/clinica/nomina/{id}", nominaId);
    }

    @McpTool(
            name = "eliminar_nomina",
            title = "Eliminar nomina",
            description = """
                    Elimina una nomina por su id. Solo MEDICO. Es irreversible: confirma con el usuario
                    la nomina concreta (importe y profesional) antes de llamarla.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = true,
                    idempotentHint = true,
                    openWorldHint = false))
    public String eliminarNomina(
            @McpToolParam(description = "Id de la nomina a eliminar") Long nominaId,
            McpTransportContext context) {
        gateway.delete(context, "/api/v1/clinica/nomina/{id}", nominaId);
        return "Nomina " + nominaId + " eliminada.";
    }

    private record NominaRequest(BigDecimal dineroAlMes, Long profesionalId) {}

    public record Nomina(Long id, BigDecimal dineroAlMes, Long profesionalId) {}
}
