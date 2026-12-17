package com.example.mcp.tools;

import com.example.mcp.gateway.GatewayClient;
import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

@Component
public class CitaTools {

    private final GatewayClient gateway;

    public CitaTools(GatewayClient gateway) {
        this.gateway = gateway;
    }

    @McpTool(
            name = "listar_citas",
            title = "Listar citas",
            description = """
                    Lista citas de la clinica. Si el usuario es PACIENTE devuelve solo sus propias citas;
                    si es MEDICO o ENFERMERO devuelve todas las citas de la clinica. Para filtrar por un
                    paciente o profesional concreto usa listar_citas_paciente o listar_citas_profesional.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Cita> listarCitas(McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/cita");
    }

    @McpTool(
            name = "obtener_cita",
            title = "Obtener cita",
            description = """
                    Devuelve una cita por su id (profesional, paciente y fecha). MEDICO y ENFERMERO pueden
                    ver cualquiera; un PACIENTE solo las suyas (si no es suya responde 403).
                    Usa listar_citas si no conoces el id.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public Cita obtenerCita(
            @McpToolParam(description = "Id de la cita") Long citaId,
            McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/cita/{id}", citaId);
    }

    @McpTool(
            name = "listar_citas_paciente",
            title = "Listar citas de un paciente",
            description = """
                    Lista las citas de un paciente concreto, ordenadas por fecha. Pensada para MEDICO o
                    ENFERMERO; un PACIENTE solo puede consultar su propio id (para eso basta listar_citas).""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Cita> listarCitasPaciente(
            @McpToolParam(description = "Id del paciente") Long pacienteId,
            McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {},
                "/api/v1/clinica/cita/paciente/{pacienteId}", pacienteId);
    }

    @McpTool(
            name = "listar_citas_profesional",
            title = "Listar citas de un profesional",
            description = """
                    Lista las citas (agenda) de un medico o enfermero, ordenadas por fecha, opcionalmente
                    acotadas a un intervalo. Solo MEDICO o ENFERMERO. Indica ambos límites o ninguno. Usa buscar_profesional para obtener profesionalId.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public List<Cita> listarCitasProfesional(
            @McpToolParam(description = "Id del profesional") Long profesionalId,
            @McpToolParam(description = "Inicio del intervalo, ISO 8601 sin zona (ejemplo: 2027-01-15T10:30:00). Obligatorio si se indica 'hasta'",
                    required = false)
            String desde,
            @McpToolParam(description = "Fin del intervalo, ISO 8601 sin zona (ejemplo: 2027-01-15T10:30:00). Obligatorio si se indica 'desde'",
                    required = false)
            String hasta,
            McpTransportContext context) {
        if ((desde == null) != (hasta == null)) {
            throw new IllegalArgumentException("Indica 'desde' y 'hasta' juntos, o ninguno de los dos");
        }
        LocalDateTime inicio = parseFecha("desde", desde);
        LocalDateTime fin = parseFecha("hasta", hasta);
        return gateway.get(context, new ParameterizedTypeReference<>() {}, b -> {
            b.path("/api/v1/clinica/cita/profesional/{profesionalId}");
            if (inicio != null) {
                b.queryParam("desde", inicio);
            }
            if (fin != null) {
                b.queryParam("hasta", fin);
            }
            return b.build(profesionalId);
        });
    }

    @McpTool(
            name = "pedir_cita",
            title = "Pedir cita",
            description = """
                    Reserva una cita para el paciente autenticado con un profesional en la fecha indicada.
                    Solo PACIENTE: el paciente se deduce de su sesion, no hay que indicarlo.
                    Usa buscar_profesional para obtener profesionalId.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = false,
                    idempotentHint = false,
                    openWorldHint = false))
    public Cita pedirCita(
            @McpToolParam(description = "Id del medico o enfermero") Long profesionalId,
            @McpToolParam(description = "Fecha y hora de la cita, ISO 8601 sin zona (ejemplo: 2027-01-15T10:30:00)") String fecha,
            McpTransportContext context) {
        CreateCitaRequest body = new CreateCitaRequest(profesionalId, parseFechaObligatoria("fecha", fecha));
        return gateway.post(context, body, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/cita");
    }

    @McpTool(
            name = "cambiar_fecha_cita",
            title = "Cambiar fecha de cita",
            description = """
                    Mueve una cita existente a otra fecha y hora, manteniendo profesional y paciente.
                    Usala para reprogramar; para cambiar tambien el profesional usa modificar_cita.
                    PACIENTE (solo sus citas), MEDICO o ENFERMERO. Sobrescribe la fecha anterior; confirma el cambio.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = true,
                    idempotentHint = true,
                    openWorldHint = false))
    public Cita cambiarFechaCita(
            @McpToolParam(description = "Id de la cita") Long citaId,
            @McpToolParam(description = "Nueva fecha y hora, ISO 8601 sin zona (ejemplo: 2027-01-15T10:30:00)") String nuevaFecha,
            McpTransportContext context) {
        return actualizar(citaId, null, null, parseFechaObligatoria("nuevaFecha", nuevaFecha), context);
    }

    @McpTool(
            name = "modificar_cita",
            title = "Modificar cita",
            description = """
                    Cambia el profesional, el paciente y/o la fecha de una cita; los campos que no indiques
                    se conservan. Si solo cambia la fecha usa cambiar_fecha_cita. PACIENTE (solo sus citas, y
                    no puede reasignarla a otro paciente), MEDICO o ENFERMERO. Confirma los cambios antes de sobrescribir los datos.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = true,
                    idempotentHint = true,
                    openWorldHint = false))
    public Cita modificarCita(
            @McpToolParam(description = "Id de la cita") Long citaId,
            @McpToolParam(description = "Nuevo profesional (usa buscar_profesional para obtener el id)",
                    required = false)
            Long profesionalId,
            @McpToolParam(description = "Nuevo paciente. Solo MEDICO o ENFERMERO; se ignora si lo usa un PACIENTE",
                    required = false)
            Long pacienteId,
            @McpToolParam(description = "Nueva fecha y hora, ISO 8601 sin zona (ejemplo: 2027-01-15T10:30:00)", required = false)
            String fecha,
            McpTransportContext context) {
        return actualizar(citaId, profesionalId, pacienteId, parseFecha("fecha", fecha), context);
    }

    @McpTool(
            name = "cancelar_cita",
            title = "Cancelar cita",
            description = """
                    Cancela (borra) una cita. Es irreversible: confirma con el usuario la cita concreta antes
                    de llamarla. PACIENTE (solo sus citas), MEDICO o ENFERMERO.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = true,
                    idempotentHint = true,
                    openWorldHint = false))
    public String cancelarCita(
            @McpToolParam(description = "Id de la cita a cancelar") Long citaId,
            McpTransportContext context) {
        gateway.delete(context, "/api/v1/clinica/cita/{id}", citaId);
        return "Cita " + citaId + " cancelada.";
    }

    // El PUT exige profesionalId y fecha siempre, y pacienteId cuando actualiza un MEDICO/ENFERMERO,
    // asi que se parte de la cita actual y se sobrescribe solo lo indicado.
    private Cita actualizar(Long citaId, Long profesionalId, Long pacienteId, LocalDateTime fecha,
                            McpTransportContext context) {
        Cita actual = obtenerCita(citaId, context);
        UpdateCitaRequest body = new UpdateCitaRequest(
                profesionalId != null ? profesionalId : actual.profesionalId(),
                pacienteId != null ? pacienteId : actual.pacienteId(),
                fecha != null ? fecha : actual.fecha());
        return gateway.put(context, body, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/cita/{id}", citaId);
    }

    private static LocalDateTime parseFechaObligatoria(String campo, String valor) {
        if (valor == null) {
            throw new IllegalArgumentException("Falta el parámetro '" + campo + "'.");
        }
        return parseFecha(campo, valor);
    }

    private static LocalDateTime parseFecha(String campo, String valor) {
        if (valor == null) {
            return null;
        }
        try {
            return LocalDateTime.parse(valor);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(
                    "'" + campo + "' debe tener formato ISO 8601 sin zona (ejemplo: 2027-01-15T10:30:00), recibido: " + valor, e);
        }
    }

    public record Cita(Long id, Long profesionalId, Long pacienteId, LocalDateTime fecha) {}

    private record CreateCitaRequest(Long profesionalId, LocalDateTime fecha) {}

    private record UpdateCitaRequest(Long profesionalId, Long pacienteId, LocalDateTime fecha) {}
}
