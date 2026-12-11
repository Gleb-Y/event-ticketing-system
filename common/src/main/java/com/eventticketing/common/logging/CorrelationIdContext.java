package com.eventticketing.common.logging;

import java.util.UUID;
import org.slf4j.MDC;

public final class CorrelationIdContext {

    public static final String HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    private CorrelationIdContext() {
    }

    public static String normalize(String value) {
        try {
            return UUID.fromString(value).toString();
        } catch (IllegalArgumentException | NullPointerException exception) {
            return UUID.randomUUID().toString();
        }
    }

    public static UUID currentOr(UUID fallback) {
        String value = MDC.get(MDC_KEY);
        return value == null ? fallback : UUID.fromString(value);
    }

    public static void run(UUID correlationId, Runnable action) {
        String previous = MDC.get(MDC_KEY);
        MDC.put(MDC_KEY, correlationId.toString());
        try {
            action.run();
        } finally {
            if (previous == null) {
                MDC.remove(MDC_KEY);
            } else {
                MDC.put(MDC_KEY, previous);
            }
        }
    }
}
