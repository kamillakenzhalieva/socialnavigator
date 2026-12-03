package com.social_navigator_ar.digest.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Запрос на оформление заказа.
 */
public class CreateOrderRequest {

    @NotNull(message = "Укажите мероприятие")
    private Long eventId;

    @NotNull(message = "Укажите тип билета")
    private Long ticketTypeId;

    @NotNull(message = "Укажите количество")
    @Min(value = 1, message = "Минимум 1 билет")
    private Integer quantity = 1;

    /** Ключ идемпотентности: повторный запрос вернёт тот же заказ. */
    private String idempotencyKey;

    public Long getEventId() { return eventId; }
    public void setEventId(Long eventId) { this.eventId = eventId; }
    public Long getTicketTypeId() { return ticketTypeId; }
    public void setTicketTypeId(Long ticketTypeId) { this.ticketTypeId = ticketTypeId; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
}
