package kz.eventticketing.identity.web;

public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
}
