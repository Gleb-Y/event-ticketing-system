package kz.eventticketing.gateway;

import com.eventticketing.common.logging.CorrelationIdContext;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdWebFilter implements WebFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(CorrelationIdWebFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String correlationId = CorrelationIdContext.normalize(
                exchange.getRequest().getHeaders().getFirst(CorrelationIdContext.HEADER));
        ServerHttpRequest request = exchange.getRequest().mutate()
                .header(CorrelationIdContext.HEADER, correlationId)
                .build();
        ServerWebExchange correlatedExchange = exchange.mutate().request(request).build();
        correlatedExchange.getResponse().getHeaders().set(CorrelationIdContext.HEADER, correlationId);

        if (request.getURI().getPath().startsWith("/api/v1/")) {
            CorrelationIdContext.run(UUID.fromString(correlationId), () ->
                    LOGGER.info("HTTP {} {}", request.getMethod(), request.getURI().getPath()));
        }
        return chain.filter(correlatedExchange)
                .doOnError(exception -> CorrelationIdContext.run(UUID.fromString(correlationId), () ->
                        LOGGER.error("Request failed: {}", exception.toString())));
    }
}
