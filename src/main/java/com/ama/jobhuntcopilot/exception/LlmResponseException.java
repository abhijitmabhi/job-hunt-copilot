package com.ama.jobhuntcopilot.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** The LLM answered, but with nothing usable. An upstream failure, so 502 and not 500. */
@ResponseStatus(HttpStatus.BAD_GATEWAY)
public class LlmResponseException extends RuntimeException {
    public LlmResponseException(String message) {
        super(message);
    }
}
