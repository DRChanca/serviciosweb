package com.example.clinica.dto.auth;

import com.example.clinica.model.Rol;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Alta pública. El usuario elige su rol ({@code PACIENTE}, {@code MEDICO} o {@code ENFERMERO}).
 * {@code nombre} es opcional: si falta se usa el {@code username} para el Paciente/Médico/Enfermero asociado.
 * {@code numeroRegistro} es obligatorio para {@code MEDICO} y no se admite para los demás roles.
 */
public record RegisterRequest(
        @NotBlank(message = "El username es obligatorio")
        @Size(max = 100, message = "El username no puede superar 100 caracteres")
        String username,

        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 6, max = 100, message = "La contraseña debe tener entre 6 y 100 caracteres")
        String password,

        @NotNull(message = "El rol es obligatorio (PACIENTE, MEDICO o ENFERMERO)")
        Rol rol,

        @Size(max = 150, message = "El nombre no puede superar 150 caracteres")
        String nombre,

        @Size(max = 100, message = "El número de registro no puede superar 100 caracteres")
        String numeroRegistro
) {
}
