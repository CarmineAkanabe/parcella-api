package com.carmineabk.parcella.exception;

import lombok.Getter;

import java.util.List;
import java.util.Map;

@Getter
public class RequestValidationException extends RuntimeException {

    private final Map<String, List<String>> errors;

    public RequestValidationException(String field, String message) {
        super(message);
        this.errors = Map.of(field, List.of(message));
    }
}