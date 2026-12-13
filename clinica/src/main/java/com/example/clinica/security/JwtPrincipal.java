package com.example.clinica.security;

import com.example.clinica.model.Rol;

public record JwtPrincipal(Long userId, String username, Rol rol) {
}
