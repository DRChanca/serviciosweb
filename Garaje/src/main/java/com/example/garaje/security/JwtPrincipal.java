package com.example.garaje.security;

public record JwtPrincipal(Long userId, String username, String role) {
}
