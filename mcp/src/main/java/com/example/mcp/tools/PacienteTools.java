package com.example.mcp.tools;

import com.example.mcp.gateway.GatewayClient;
import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PacienteTools {

    private final GatewayClient gateway;

    public PacienteTools(GatewayClient gateway) {
        this.gateway = gateway;
    }

    @McpTool(
            name = "listar_pacientes",
            title = "Listar pacientes",
            description = """
                    Devuelve todos los pacientes de la clinica. Si conoces el nombre, usa mejor buscar_paciente.
                    Solo MEDICO o ENFERMERO; un PACIENTE recibira 403 (debe usar obtener_mi_perfil_paciente).""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Paciente> listarPacientes(McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/paciente");
    }

    @McpTool(
            name = "buscar_paciente",
            title = "Buscar paciente",
            description = """
                    Busca pacientes cuyo nombre contenga el texto indicado (sin distinguir mayusculas).
                    Usala cuando el usuario mencione a un paciente por su nombre y necesites su id.
                    Devuelve una lista vacia si no hay coincidencias. Solo MEDICO o ENFERMERO; un PACIENTE recibira 403.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Paciente> buscarPaciente(
            @McpToolParam(description = "Nombre o parte del nombre del paciente, no vacio, p. ej. 'Lopez'")
            String nombre,
            McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {},
                b -> b.path("/api/v1/clinica/paciente/buscar").queryParam("nombre", "{nombre}").build(nombre));
    }

    @McpTool(
            name = "obtener_paciente",
            title = "Obtener paciente",
            description = """
                    Devuelve un paciente por su id. MEDICO y ENFERMERO pueden consultar cualquiera;
                    un PACIENTE solo su propio id. Para consultar el perfil propio sin saber su id, usa obtener_mi_perfil_paciente.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public Paciente obtenerPaciente(
            @McpToolParam(description = "Id numerico del paciente, p. ej. 12") Long pacienteId,
            McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/paciente/{id}", pacienteId);
    }

    @McpTool(
            name = "obtener_mi_perfil_paciente",
            title = "Obtener mi perfil de paciente",
            description = """
                    Devuelve el perfil de paciente del usuario autenticado (incluido su id de paciente).
                    Usala cuando un PACIENTE pregunte por sus datos o necesites su id. Solo rol PACIENTE;
                    MEDICO o ENFERMERO recibiran 403. Responde 404 si el usuario no tiene perfil de paciente vinculado.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public Paciente obtenerMiPerfilPaciente(McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/paciente/me");
    }

    @McpTool(
            name = "crear_paciente",
            title = "Crear paciente",
            description = """
                    Da de alta un paciente nuevo y devuelve el paciente creado con su id. Solo MEDICO o ENFERMERO.
                    Opcionalmente se vincula a una cuenta de usuario existente con rol PACIENTE; si ese usuario
                    no existe responde 404, si no tiene rol PACIENTE 400 y si ya esta vinculado a otro paciente 409.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = false,
                    idempotentHint = false,
                    openWorldHint = false))
    public Paciente crearPaciente(
            @McpToolParam(description = "Nombre completo del paciente, obligatorio, maximo 150 caracteres, p. ej. 'Ana Lopez Garcia'")
            String nombre,
            @McpToolParam(description = "Id de la cuenta de usuario (rol PACIENTE) a vincular, p. ej. 7. Omitir si el paciente no tiene cuenta",
                    required = false)
            Long usuarioId,
            McpTransportContext context) {
        return gateway.post(context, new PacienteRequest(nombre, usuarioId),
                new ParameterizedTypeReference<>() {}, "/api/v1/clinica/paciente");
    }

    @McpTool(
            name = "actualizar_paciente",
            title = "Actualizar paciente",
            description = """
                    Reemplaza el nombre y la cuenta de usuario vinculada de un paciente existente. Solo MEDICO o ENFERMERO.
                    Es una sustitucion completa: si no se envia usuarioId, el paciente queda DESVINCULADO de su cuenta,
                    para conservarla consulta obtener_paciente y reenvía su usuarioId. Confirma antes de sobrescribir los datos.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = true,
                    idempotentHint = true,
                    openWorldHint = false))
    public Paciente actualizarPaciente(
            @McpToolParam(description = "Id numerico del paciente a modificar, p. ej. 12") Long pacienteId,
            @McpToolParam(description = "Nuevo nombre completo, obligatorio, maximo 150 caracteres, p. ej. 'Ana Lopez Garcia'")
            String nombre,
            @McpToolParam(description = "Id de la cuenta de usuario (rol PACIENTE) vinculada, p. ej. 7. Si se omite, se elimina el vinculo",
                    required = false)
            Long usuarioId,
            McpTransportContext context) {
        return gateway.put(context, new PacienteRequest(nombre, usuarioId),
                new ParameterizedTypeReference<>() {}, "/api/v1/clinica/paciente/{id}", pacienteId);
    }

    @McpTool(
            name = "eliminar_paciente",
            title = "Eliminar paciente",
            description = """
                    Elimina un paciente de forma irreversible; confirma con el usuario antes de llamarla. Solo MEDICO o ENFERMERO.
                    404 si no existe; 409 si el paciente aun tiene citas o tratamientos asociados.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = true,
                    idempotentHint = true,
                    openWorldHint = false))
    public String eliminarPaciente(
            @McpToolParam(description = "Id numerico del paciente a eliminar, p. ej. 12") Long pacienteId,
            McpTransportContext context) {
        gateway.delete(context, "/api/v1/clinica/paciente/{id}", pacienteId);
        return "Paciente " + pacienteId + " eliminado.";
    }

    private record PacienteRequest(String nombre, Long usuarioId) {}

    public record Paciente(Long id, String nombre, Long usuarioId) {}
}
