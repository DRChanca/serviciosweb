package com.example.mcp.tools;

import com.example.mcp.gateway.GatewayClient;
import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

// Login y registro no se exponen: el JWT lo configura el cliente MCP, nunca pasa por el LLM.
@Component
public class AuthTools {

    private final GatewayClient gateway;

    public AuthTools(GatewayClient gateway) {
        this.gateway = gateway;
    }

    @McpTool(
            name = "obtener_mi_usuario",
            title = "Obtener mi usuario",
            description = """
                    Devuelve la cuenta del usuario autenticado: id de usuario, username y rol (PACIENTE, MEDICO o ENFERMERO).
                    Disponible para cualquier usuario autenticado. Úsala para conocer su rol. El id devuelto es el de la
                    cuenta. Para conocer el id del perfil de paciente, usa obtener_mi_perfil_paciente.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public Usuario obtenerMiUsuario(McpTransportContext context) {
        return gateway.get(context, new ParameterizedTypeReference<>() {}, "/api/v1/clinica/auth/me");
    }

    public record Usuario(Long id, String username, String rol) {}
}
