package com.example.mcp.tools;

import com.example.mcp.gateway.GatewayClient;
import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ProfesionalTools {

    private final GatewayClient gateway;

    public ProfesionalTools(GatewayClient gateway) {
        this.gateway = gateway;
    }

    @McpTool(
            name = "buscar_profesional",
            title = "Buscar profesional",
            description = """
                    Busca medicos y enfermeros de la clinica cuyo nombre contenga el texto indicado.
                    Usala cuando el usuario mencione a un profesional por su nombre y necesites su id
                    (por ejemplo, antes de pedir una cita con él). Cualquier usuario autenticado.""",
            // Hay que poner todas: por defecto destructiveHint y openWorldHint valen true.
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Profesional> buscarProfesional(
            @McpToolParam(description = "Nombre o parte del nombre del profesional, p. ej. 'Garcia'")
            String nombre,
            // Lo inyecta Spring AI y no aparece en el esquema de la tool.
            McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {},
                b -> b.path("/api/v1/clinica/profesional/buscar").queryParam("nombre", "{nombre}").build(nombre));
    }

    @McpTool(
            name = "listar_profesionales",
            title = "Listar profesionales",
            description = """
                    Devuelve todos los profesionales de la clinica (medicos y enfermeros; el campo tipo los distingue).
                    Si conoces el nombre usa mejor buscar_profesional; para un solo tipo, listar_medicos o listar_enfermeros.
                    Cualquier usuario autenticado.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Profesional> listarProfesionales(McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/profesional");
    }

    @McpTool(
            name = "listar_medicos",
            title = "Listar medicos",
            description = """
                    Devuelve solo los medicos de la clinica. Usala cuando el usuario pida medicos en concreto;
                    para todos los profesionales usa listar_profesionales. Cualquier usuario autenticado.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Profesional> listarMedicos(McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/profesional/medico");
    }

    @McpTool(
            name = "listar_enfermeros",
            title = "Listar enfermeros",
            description = """
                    Devuelve solo los enfermeros de la clinica. Usala cuando el usuario pida enfermeros en concreto;
                    para todos los profesionales usa listar_profesionales. Cualquier usuario autenticado.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Profesional> listarEnfermeros(McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/profesional/enfermero");
    }

    @McpTool(
            name = "obtener_profesional",
            title = "Obtener profesional",
            description = """
                    Devuelve un profesional (medico o enfermero) por su id, con su tipo, numero de registro y cupo de coches.
                    Si solo tienes el nombre, obten antes el id con buscar_profesional. Cualquier usuario autenticado; 404 si no existe.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public Profesional obtenerProfesional(
            @McpToolParam(description = "Id numerico del profesional, p. ej. 3") Long profesionalId,
            McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/profesional/{id}", profesionalId);
    }

    @McpTool(
            name = "crear_medico",
            title = "Crear medico",
            description = """
                    Da de alta un medico y lo devuelve con su id. Solo MEDICO o ENFERMERO. El numero de registro es obligatorio
                    y unico (409 si ya existe). Opcionalmente se vincula a una cuenta de usuario con rol MEDICO:
                    404 si no existe, 400 si tiene otro rol, 409 si ya esta vinculada a otro profesional.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = false,
                    idempotentHint = false,
                    openWorldHint = false))
    public Profesional crearMedico(
            @McpToolParam(description = "Nombre completo del medico, obligatorio, maximo 150 caracteres, p. ej. 'Luis Garcia Perez'")
            String nombre,
            @McpToolParam(description = "Numero de registro (colegiado), obligatorio y unico, maximo 100 caracteres, p. ej. 'COL-28-12345'")
            String numeroRegistro,
            @McpToolParam(description = "Id de la cuenta de usuario (rol MEDICO) a vincular, p. ej. 5. Omitir si no tiene cuenta",
                    required = false)
            Long usuarioId,
            McpTransportContext context) {
        return gateway.post(context, new CreateMedicoRequest(nombre, numeroRegistro, usuarioId),
                new ParameterizedTypeReference<>() {}, "/api/v1/clinica/profesional/medico");
    }

    @McpTool(
            name = "crear_enfermero",
            title = "Crear enfermero",
            description = """
                    Da de alta un enfermero y lo devuelve con su id. Solo MEDICO o ENFERMERO. Los enfermeros no tienen
                    numero de registro. Opcionalmente se vincula a una cuenta de usuario con rol ENFERMERO:
                    404 si no existe, 400 si tiene otro rol, 409 si ya esta vinculada a otro profesional.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = false,
                    idempotentHint = false,
                    openWorldHint = false))
    public Profesional crearEnfermero(
            @McpToolParam(description = "Nombre completo del enfermero, obligatorio, maximo 150 caracteres, p. ej. 'Marta Ruiz Gil'")
            String nombre,
            @McpToolParam(description = "Id de la cuenta de usuario (rol ENFERMERO) a vincular, p. ej. 6. Omitir si no tiene cuenta",
                    required = false)
            Long usuarioId,
            McpTransportContext context) {
        return gateway.post(context, new CreateEnfermeroRequest(nombre, usuarioId),
                new ParameterizedTypeReference<>() {}, "/api/v1/clinica/profesional/enfermero");
    }

    @McpTool(
            name = "actualizar_profesional",
            title = "Actualizar profesional",
            description = """
                    Reemplaza nombre, numero de registro y cuenta vinculada de un medico o enfermero. Solo MEDICO o ENFERMERO.
                    Es una sustitucion completa: consulta antes obtener_profesional y reenvia lo que no cambie; sin usuarioId
                    el profesional queda desvinculado. Un médico exige numeroRegistro; omítelo para un enfermero. Confirma los cambios.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = true,
                    idempotentHint = true,
                    openWorldHint = false))
    public Profesional actualizarProfesional(
            @McpToolParam(description = "Id numerico del profesional a modificar, p. ej. 3") Long profesionalId,
            @McpToolParam(description = "Nuevo nombre completo, obligatorio, maximo 150 caracteres, p. ej. 'Luis Garcia Perez'")
            String nombre,
            @McpToolParam(description = "Numero de registro, maximo 100 caracteres. Obligatorio si es medico; omitir si es enfermero",
                    required = false)
            String numeroRegistro,
            @McpToolParam(description = "Id de la cuenta de usuario vinculada (rol igual al tipo del profesional), p. ej. 5. Si se omite, se elimina el vinculo",
                    required = false)
            Long usuarioId,
            McpTransportContext context) {
        return gateway.put(context, new UpdateProfesionalRequest(nombre, numeroRegistro, usuarioId),
                new ParameterizedTypeReference<>() {}, "/api/v1/clinica/profesional/{id}", profesionalId);
    }

    @McpTool(
            name = "eliminar_profesional",
            title = "Eliminar profesional",
            description = """
                    Elimina un medico o enfermero de forma irreversible; confirma con el usuario antes de llamarla.
                    Solo MEDICO o ENFERMERO. 404 si no existe; 409 si tiene referencias que impiden eliminarlo, como citas, tratamientos o nóminas.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = true,
                    idempotentHint = true,
                    openWorldHint = false))
    public String eliminarProfesional(
            @McpToolParam(description = "Id numerico del profesional a eliminar, p. ej. 3") Long profesionalId,
            McpTransportContext context) {
        gateway.delete(context, "/api/v1/clinica/profesional/{id}", profesionalId);
        return "Profesional " + profesionalId + " eliminado.";
    }

    private record CreateMedicoRequest(String nombre, String numeroRegistro, Long usuarioId) {}

    private record CreateEnfermeroRequest(String nombre, Long usuarioId) {}

    private record UpdateProfesionalRequest(String nombre, String numeroRegistro, Long usuarioId) {}

    public record Profesional(Long id, String tipo, String nombre, String numeroRegistro, int maxCoches, Long usuarioId) {}
}
