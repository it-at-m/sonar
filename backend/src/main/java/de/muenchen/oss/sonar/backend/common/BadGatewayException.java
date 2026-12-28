package de.muenchen.oss.sonar.backend.common;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@SuppressWarnings("PMD.MissingSerialVersionUID")
public class BadGatewayException extends ResponseStatusException {

    public BadGatewayException(final String message) {
        super(HttpStatus.BAD_GATEWAY, message);
    }

    public BadGatewayException(final String message, final Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, message, cause);
    }
}
