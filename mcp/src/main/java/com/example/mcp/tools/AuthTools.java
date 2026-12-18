package com.example.mcp.tools;

import com.example.mcp.config.McpAuthConfig;
import com.example.mcp.gateway.GatewayClient;
import com.example.mcp.gateway.SessionTokens;
import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

// El JWT puede llegar de dos formas: en la cabecera Authorization del cliente MCP (no pasa por el LLM)
// o con iniciar_sesion, que lo guarda en el servidor para esta sesion MCP. El JWT nunca se devuelve al LLM.
@Component
public class AuthTools {

    private final GatewayClient gateway;
    private final SessionTokens sessionTokens;

    public AuthTools(GatewayClient gateway, SessionTokens sessionTokens) {
        this.gateway = gateway;
        this.sessionTokens = sessionTokens;
    }

    @McpTool(
            name = "iniciar_sesion",
            title = "Iniciar sesión",
            description = """
                    Inicia sesión en la clínica con username y contraseña. A partir de ahí el resto de herramientas
                    actúan como ese usuario durante esta conversación, hasta que la sesión caduque o se use
                    cerrar_sesion. Úsala cuando otra herramienta responda que no hay sesión iniciada. Pide las
                    credenciales al usuario; nunca las inventes. Devuelve el usuario y su rol.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public Sesion iniciarSesion(
            @McpToolParam(description = "Username de la cuenta de la clínica") String username,
            @McpToolParam(description = "Contraseña de la cuenta") String password,
            McpTransportContext context) {
        String sessionId = sessionId(context);
        Login login = gateway.postSinAutenticar(new Credenciales(username, password),
                new ParameterizedTypeReference<>() {}, "/api/v1/clinica/auth/login");
        sessionTokens.save(sessionId, login.accessToken(), login.expiresIn());
        return new Sesion(login.user(), login.expiresIn());
    }

    @McpTool(
            name = "cerrar_sesion",
            title = "Cerrar sesión",
            description = """
                    Cierra la sesión abierta con iniciar_sesion en esta conversación. No afecta a un token
                    configurado en el propio cliente MCP.""",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = false,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public String cerrarSesion(McpTransportContext context) {
        return sessionTokens.remove(sessionId(context)) ? "Sesión cerrada." : "No había ninguna sesión iniciada.";
    }

    private static String sessionId(McpTransportContext context) {
        Object sessionId = context == null ? null : context.get(McpAuthConfig.SESSION_ID);
        if (sessionId == null) {
            throw new IllegalStateException("El cliente MCP no ha enviado la cabecera Mcp-Session-Id.");
        }
        return sessionId.toString();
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

    public record Sesion(Usuario usuario, long caducaEnSegundos) {}

    private record Credenciales(String username, String password) {}

    private record Login(String accessToken, long expiresIn, Usuario user) {}
}
