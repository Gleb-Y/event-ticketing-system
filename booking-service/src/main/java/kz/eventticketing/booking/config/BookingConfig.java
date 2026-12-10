package kz.eventticketing.booking.config;

import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(BookingProperties.class)
public class BookingConfig {

    /** Injected instead of calling Instant.now() directly, so tests can use a fixed time. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
