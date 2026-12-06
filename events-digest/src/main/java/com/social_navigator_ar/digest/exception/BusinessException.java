package com.social_navigator_ar.digest.exception;

/**
 * Нарушение бизнес-правила (мест нет, продажи закрыты, нет прав и т.п.) — 409/400.
 */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
