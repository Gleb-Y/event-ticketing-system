package kz.eventticketing.identity.application;

public record AccessToken(String value, long expiresInSeconds) {
}
