package com.eventticketing.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security")
public record CommonSecurityProperties(String jwtSecret, String allowedOrigin) {
}
