package com.eventticketing.common.error;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponseException;

class CommonExceptionHandlerTest {

    @Test
    void preservesStatusFromSpringErrorResponses() {
        CommonExceptionHandler handler = new CommonExceptionHandler();

        assertEquals(HttpStatus.NOT_FOUND.value(),
                handler.handleUnexpected(new ErrorResponseException(HttpStatus.NOT_FOUND)).getStatus());
    }

    @Test
    void mapsAccessDeniedToForbidden() {
        CommonExceptionHandler handler = new CommonExceptionHandler();

        assertEquals(HttpStatus.FORBIDDEN.value(),
                handler.handleAccessDenied(new AccessDeniedException("Not allowed")).getStatus());
    }

    @Test
    void mapsDomainExceptions() {
        CommonExceptionHandler handler = new CommonExceptionHandler();

        assertEquals(404, handler.handleNotFound(new NotFoundException("missing")).getStatus());
        assertEquals(409, handler.handleBusinessRule(new BusinessRuleException("rule")).getStatus());
    }
}
