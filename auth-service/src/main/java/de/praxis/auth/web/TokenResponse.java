package de.praxis.auth.web;

public record TokenResponse(String accessToken, String tokenType, long expiresIn, String username, String role) {
}
