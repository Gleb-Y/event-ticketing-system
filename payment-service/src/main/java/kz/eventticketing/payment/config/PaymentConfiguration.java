package kz.eventticketing.payment.config;

import java.time.Clock;
import java.util.Optional;
import kz.eventticketing.payment.application.PaymentProperties;
import kz.eventticketing.payment.application.PaymentProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(PaymentProperties.class)
public class PaymentConfiguration {

    @Bean
    Clock paymentClock() {
        return Clock.systemUTC();
    }

    @Bean
    @ConditionalOnMissingBean(PaymentProvider.class)
    PaymentProvider simulatedPaymentProvider(PaymentProperties properties) {
        return paymentToken -> properties.declinedToken().equals(paymentToken)
                ? Optional.of("TEST_CARD_DECLINED")
                : Optional.empty();
    }
}
