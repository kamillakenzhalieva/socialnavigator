package com.social_navigator_ar.demo.model.enums;

/**
 * Тип аккаунта пользователя.
 * PARENT       — родитель/законный представитель (обычный пользователь карты);
 * ORGANIZATION — организация, оказывающая услуги (привязка к точке на карте);
 * SPECIALIST   — частный специалист (загружает подтверждающие документы).
 */
public enum AccountType {
    PARENT,
    ORGANIZATION,
    SPECIALIST
}
