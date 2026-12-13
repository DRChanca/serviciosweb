package com.example.clinica.service;

import com.example.clinica.dto.auth.AuthResponse;
import com.example.clinica.dto.auth.LoginRequest;
import com.example.clinica.dto.auth.RegisterRequest;
import com.example.clinica.dto.auth.UserProfileResponse;
import com.example.clinica.exception.DuplicateResourceException;
import com.example.clinica.exception.ResourceNotFoundException;
import com.example.clinica.model.Enfermero;
import com.example.clinica.model.Medico;
import com.example.clinica.model.Paciente;
import com.example.clinica.model.Rol;
import com.example.clinica.model.Usuario;
import com.example.clinica.repository.EnfermeroRepository;
import com.example.clinica.repository.MedicoRepository;
import com.example.clinica.repository.PacienteRepository;
import com.example.clinica.repository.UsuarioRepository;
import com.example.clinica.security.JwtService;
import com.example.clinica.security.UsuarioDetails;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PacienteRepository pacienteRepository;
    private final MedicoRepository medicoRepository;
    private final EnfermeroRepository enfermeroRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(UsuarioRepository usuarioRepository, PacienteRepository pacienteRepository,
                       MedicoRepository medicoRepository, EnfermeroRepository enfermeroRepository,
                       PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager,
                       JwtService jwtService) {
        this.usuarioRepository = usuarioRepository;
        this.pacienteRepository = pacienteRepository;
        this.medicoRepository = medicoRepository;
        this.enfermeroRepository = enfermeroRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    /**
     * Registra un usuario con el rol elegido y, en la misma transacción, crea su {@link Paciente},
     * {@link Medico} (con {@code numeroRegistro}) o {@link Enfermero} vinculado
     * (con {@code nombre}, o el {@code username} si no se indicó).
     */
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String username = Usuario.normalizeUsername(request.username());
        String numeroRegistro = resolveNumeroRegistro(request);

        if (usuarioRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateResourceException("Ya existe un usuario con ese username");
        }
        if (request.rol() == Rol.MEDICO && medicoRepository.existsByNumeroRegistro(numeroRegistro)) {
            throw new DuplicateResourceException("Ya existe un médico con ese número de registro");
        }
        Usuario usuario = usuarioRepository.saveAndFlush(
                new Usuario(username, passwordEncoder.encode(request.password()), request.rol()));

        String nombre = request.nombre() == null || request.nombre().isBlank()
                ? username
                : request.nombre().trim();
        switch (usuario.getRol()) {
            case PACIENTE -> pacienteRepository.save(new Paciente(nombre, usuario));
            case MEDICO -> medicoRepository.save(new Medico(nombre, usuario, numeroRegistro));
            case ENFERMERO -> enfermeroRepository.save(new Enfermero(nombre, usuario));
        }
        return toAuthResponse(usuario);
    }

    /** Valida {@code numeroRegistro} según el rol antes de persistir nada; devuelve el valor recortado o {@code null}. */
    private static String resolveNumeroRegistro(RegisterRequest request) {
        boolean informado = request.numeroRegistro() != null && !request.numeroRegistro().isBlank();
        if (request.rol() == Rol.MEDICO) {
            if (!informado) {
                throw new IllegalArgumentException("El número de registro es obligatorio para el rol MEDICO");
            }
            return request.numeroRegistro().trim();
        }
        if (informado) {
            throw new IllegalArgumentException("El número de registro solo puede indicarse para el rol MEDICO");
        }
        return null;
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String username = Usuario.normalizeUsername(request.username());
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(username, request.password()));
        Usuario usuario = authentication.getPrincipal() instanceof UsuarioDetails details
                ? details.getUsuario()
                : usuarioRepository.findByUsernameIgnoreCase(username)
                        .orElseThrow(() -> new BadCredentialsException("Credenciales inválidas"));
        return toAuthResponse(usuario);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentUser(String username) {
        return usuarioRepository.findByUsernameIgnoreCase(Usuario.normalizeUsername(username))
                .map(UserProfileResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }

    private AuthResponse toAuthResponse(Usuario usuario) {
        return AuthResponse.bearer(jwtService.generateToken(usuario), jwtService.getExpirationSeconds(),
                UserProfileResponse.from(usuario));
    }
}
