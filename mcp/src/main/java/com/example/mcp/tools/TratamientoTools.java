package com.example.mcp.tools;

import com.example.mcp.gateway.GatewayClient;
import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriBuilder;

import java.util.List;

@Component
public class TratamientoTools {

    private static final String BASE = "/api/v1/clinica/tratamiento";

    private final GatewayClient gateway;

    public TratamientoTools(GatewayClient gateway) {
        this.gateway = gateway;
    }

    @McpTool(
            name = "listar_tratamientos",
            title = "Listar tratamientos",
            description = """
                    Lista tratamientos, opcionalmente filtrados por estado (FINALIZADO, EN_CURSO o PARADO).
                    Cualquier usuario autenticado: un PACIENTE solo recibe sus propios tratamientos; MEDICO y
                    ENFERMERO reciben todos. Para un paciente o profesional concreto usa listar_tratamientos_paciente
                    o listar_tratamientos_profesional.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Tratamiento> listarTratamientos(
            @McpToolParam(description = "Estado por el que filtrar: FINALIZADO, EN_CURSO o PARADO. Omitir para todos.",
                    required = false)
            EstadoTratamiento estado,
            McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {},
                b -> withEstado(b.path(BASE), estado).build());
    }

    @McpTool(
            name = "obtener_tratamiento",
            title = "Obtener tratamiento",
            description = """
                    Devuelve un tratamiento por su id. MEDICO o ENFERMERO pueden ver cualquiera; un PACIENTE solo
                    los suyos (si no es suyo o no existe, la clinica responde 403).""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public Tratamiento obtenerTratamiento(
            @McpToolParam(description = "Id del tratamiento") Long tratamientoId,
            McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, BASE + "/{id}", tratamientoId);
    }

    @McpTool(
            name = "listar_tratamientos_paciente",
            title = "Listar tratamientos de un paciente",
            description = """
                    Lista los tratamientos de un paciente concreto, opcionalmente filtrados por estado
                    (FINALIZADO, EN_CURSO o PARADO). Requiere rol MEDICO o ENFERMERO, o ser ese mismo paciente.
                    Si solo tienes su nombre, usa buscar_paciente.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Tratamiento> listarTratamientosPaciente(
            @McpToolParam(description = "Id del paciente") Long pacienteId,
            @McpToolParam(description = "Estado por el que filtrar: FINALIZADO, EN_CURSO o PARADO. Omitir para todos.",
                    required = false)
            EstadoTratamiento estado,
            McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {},
                b -> withEstado(b.path(BASE + "/paciente/{pacienteId}"), estado).build(pacienteId));
    }

    @McpTool(
            name = "listar_tratamientos_profesional",
            title = "Listar tratamientos de un profesional",
            description = """
                    Lista los tratamientos asignados a un medico o enfermero. Requiere rol MEDICO o ENFERMERO.
                    Si solo tienes el nombre del profesional, obten su id con buscar_profesional.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Tratamiento> listarTratamientosProfesional(
            @McpToolParam(description = "Id del profesional (medico o enfermero)") Long profesionalId,
            McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {},
                BASE + "/profesional/{profesionalId}", profesionalId);
    }

    @McpTool(
            name = "crear_tratamiento",
            title = "Crear tratamiento",
            description = """
                    Crea un tratamiento para un paciente. Requiere rol MEDICO o ENFERMERO; el profesional
                    responsable sera siempre el usuario autenticado, no se puede indicar otro.
                    Si no se indica estado, empieza EN_CURSO.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = false,
                    idempotentHint = false,
                    openWorldHint = false))
    public Tratamiento crearTratamiento(
            @McpToolParam(description = "Nombre del tratamiento, maximo 150 caracteres") String nombre,
            @McpToolParam(description = "Id del paciente que recibe el tratamiento") Long pacienteId,
            @McpToolParam(description = "Estado inicial: FINALIZADO, EN_CURSO o PARADO. Por defecto EN_CURSO.",
                    required = false)
            EstadoTratamiento estado,
            McpTransportContext context) {
        return gateway.post(context, new CreateTratamientoRequest(nombre, pacienteId, estado),
                new ParameterizedTypeReference<>() {}, BASE);
    }

    @McpTool(
            name = "actualizar_tratamiento",
            title = "Actualizar tratamiento",
            description = """
                    Modifica nombre, profesional, paciente y/o estado de un tratamiento existente; los campos que
                    no indiques se conservan. Requiere rol MEDICO o ENFERMERO. Para cambiar solo el estado usa
                    cambiar_estado_tratamiento. Sobrescribe los datos actuales: confirma los cambios con el usuario.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = true,
                    idempotentHint = true,
                    openWorldHint = false))
    public Tratamiento actualizarTratamiento(
            @McpToolParam(description = "Id del tratamiento a modificar") Long tratamientoId,
            @McpToolParam(description = "Nuevo nombre, maximo 150 caracteres", required = false) String nombre,
            @McpToolParam(description = "Id del nuevo profesional responsable (obtenlo con buscar_profesional)",
                    required = false)
            Long profesionalId,
            @McpToolParam(description = "Id del nuevo paciente", required = false) Long pacienteId,
            @McpToolParam(description = "Nuevo estado: FINALIZADO, EN_CURSO o PARADO", required = false)
            EstadoTratamiento estado,
            McpTransportContext context) {
        // El PUT exige todos los campos y, si profesionalId llega nulo, reasigna el tratamiento al
        // profesional autenticado; por eso se rellenan los omitidos con los valores actuales.
        Tratamiento actual = obtenerTratamiento(tratamientoId, context);
        var request = new UpdateTratamientoRequest(
                nombre != null ? nombre : actual.nombre(),
                profesionalId != null ? profesionalId : actual.profesionalId(),
                pacienteId != null ? pacienteId : actual.pacienteId(),
                estado != null ? estado : actual.estado());
        return gateway.put(context, request, new ParameterizedTypeReference<>() {}, BASE + "/{id}", tratamientoId);
    }

    @McpTool(
            name = "cambiar_estado_tratamiento",
            title = "Cambiar estado de tratamiento",
            description = """
                    Cambia solo el estado de un tratamiento (FINALIZADO, EN_CURSO o PARADO), conservando el resto
                    de datos. Requiere rol MEDICO o ENFERMERO. Confirma antes de sobrescribir el estado anterior.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = true,
                    idempotentHint = true,
                    openWorldHint = false))
    public Tratamiento cambiarEstadoTratamiento(
            @McpToolParam(description = "Id del tratamiento") Long tratamientoId,
            @McpToolParam(description = "Nuevo estado: FINALIZADO, EN_CURSO o PARADO") EstadoTratamiento estado,
            McpTransportContext context) {
        if (estado == null) {
            throw new IllegalArgumentException("Falta el parámetro 'estado'.");
        }
        return actualizarTratamiento(tratamientoId, null, null, null, estado, context);
    }

    @McpTool(
            name = "eliminar_tratamiento",
            title = "Eliminar tratamiento",
            description = """
                    Borra definitivamente un tratamiento. Requiere rol MEDICO o ENFERMERO. Es irreversible:
                    confirma con el usuario antes de llamarla. Si solo quieres darlo por terminado, usa
                    cambiar_estado_tratamiento con FINALIZADO.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = true,
                    idempotentHint = true,
                    openWorldHint = false))
    public String eliminarTratamiento(
            @McpToolParam(description = "Id del tratamiento a borrar") Long tratamientoId,
            McpTransportContext context) {
        gateway.delete(context, BASE + "/{id}", tratamientoId);
        return "Tratamiento " + tratamientoId + " eliminado.";
    }

    private static UriBuilder withEstado(UriBuilder builder, EstadoTratamiento estado) {
        return estado != null ? builder.queryParam("estado", estado.name()) : builder;
    }

    public enum EstadoTratamiento {
        FINALIZADO, EN_CURSO, PARADO
    }

    public record Tratamiento(Long id, String nombre, Long profesionalId, Long pacienteId, EstadoTratamiento estado) {}

    private record CreateTratamientoRequest(String nombre, Long pacienteId, EstadoTratamiento estado) {}

    private record UpdateTratamientoRequest(String nombre, Long profesionalId, Long pacienteId, EstadoTratamiento estado) {}
}
