package com.example.clinica.dto.auth;

import com.example.clinica.model.Rol;
import com.example.clinica.model.Usuario;

public record UserProfileResponse(Long id, String username, Rol rol) {

    public static UserProfileResponse from(Usuario usuario) {
        return new UserProfileResponse(usuario.getId(), usuario.getUsername(), usuario.getRol());
    }
}
