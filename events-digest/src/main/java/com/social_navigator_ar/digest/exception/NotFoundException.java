package com.social_navigator_ar.digest.exception;

/**
 * Сущность не найдена — 404.
 */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
