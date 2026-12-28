package dev.orderflow.adapter.in.web;

import dev.orderflow.domain.OrderException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** The only place that knows which HTTP status a business rejection gets (RFC 9457). */
@RestControllerAdvice
class ProblemHandler {

    @ExceptionHandler(OrderException.class)
    ProblemDetail rejected(OrderException e) {
        HttpStatus status = switch (e.reason()) {
            case INVALID -> HttpStatus.BAD_REQUEST;
            case UNKNOWN_PRODUCT, KEY_REUSED -> HttpStatus.UNPROCESSABLE_CONTENT;
            case OUT_OF_STOCK -> HttpStatus.CONFLICT;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
        };
        return ProblemDetail.forStatusAndDetail(status, e.getMessage());
    }
}
