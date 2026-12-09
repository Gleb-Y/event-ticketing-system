package kz.eventticketing.event.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "event.kafka")
public record EventKafkaProperties(
        String reservationCommandsTopic,
        String reservationResultsTopic,
        String deadLetterSuffix,
        long maxRetries,
        Duration retryBackoff) {
}
