package io.github.marg4ryn.strata.common.exception.handler;


public record ErrorResponseDTO(String error, String message, int errorCode) {
}
