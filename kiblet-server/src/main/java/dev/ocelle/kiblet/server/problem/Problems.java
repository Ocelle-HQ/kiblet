// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.problem;

import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.store.StoreFailed;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import org.apache.catalina.connector.ClientAbortException;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.firewall.RequestRejectedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Answers for every address that cannot do what was asked, in one shape. An address throws a {@link Problem}, lets the
 * exceptions of the core through, or throws an {@link AccessDeniedException} for the refusal.
 */
@RestControllerAdvice
class Problems {

    private static final Logger LOG = LoggerFactory.getLogger(Problems.class);

    @ExceptionHandler
    ResponseEntity<Map<String, Object>> problem(Problem problem) {
        return answer(problem, HttpHeaders.EMPTY);
    }

    @ExceptionHandler
    ResponseEntity<Map<String, Object>> refused(Refused refused) {
        return answer(Problem.of(refused.reason()), HttpHeaders.EMPTY);
    }

    @ExceptionHandler
    ResponseEntity<Map<String, Object>> storeFailed(StoreFailed failure) {
        LOG.error("The storage failed", failure);
        return answer(Problem.storageFailed(), HttpHeaders.EMPTY);
    }

    /** For these the doors have the answer. */
    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class, RequestRejectedException.class})
    void refusal(RuntimeException refusal) {
        throw refusal;
    }

    @ExceptionHandler
    ResponseEntity<Map<String, Object>> other(Exception failure) {
        // The headers say, for example, which methods the address has.
        if (failure instanceof ErrorResponse known && known.getStatusCode().is4xxClientError()) {
            return answer(Problem.of(known.getStatusCode().value()), known.getHeaders());
        }
        // The message of these holds what was sent, so it does not go into the log.
        if (failure instanceof HttpMessageNotReadableException || failure instanceof TypeMismatchException
                || failure instanceof InvalidParameterException) {
            return answer(Problem.badRequest(), HttpHeaders.EMPTY);
        }
        if (!isConnectionClosed(failure)) {
            LOG.error("A request failed", failure);
        }
        return answer(Problem.failed(), HttpHeaders.EMPTY);
    }

    /**
     * Anybody can close a connection, and must not fill the log with it. Only by the type that Tomcat has for its own
     * connections: a storage adapter can lose a connection too, with the same words, and that is a fault.
     */
    private static boolean isConnectionClosed(Throwable failure) {
        return Stream.iterate(failure, Objects::nonNull, Throwable::getCause)
                .anyMatch(ClientAbortException.class::isInstance);
    }

    private static ResponseEntity<Map<String, Object>> answer(Problem problem, HttpHeaders headers) {
        var answer = ResponseEntity.status(problem.status()).headers(headers)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON);
        var seconds = problem.data().get(Problem.RETRY_AFTER_SECONDS);
        if (seconds != null) {
            answer.header(HttpHeaders.RETRY_AFTER, seconds.toString());
        }
        return answer.body(problem.content());
    }

    /** For what fails outside of an address. The server asks here; no rule opens it to a visitor. */
    @RestController
    static class ErrorPage implements ErrorController {

        @RequestMapping("${spring.web.error.path:/error}")
        ResponseEntity<Map<String, Object>> error(HttpServletRequest request) {
            return answer(Problem.of((int) request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE)),
                    HttpHeaders.EMPTY);
        }
    }
}
