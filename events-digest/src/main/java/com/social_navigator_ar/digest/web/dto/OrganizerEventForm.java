package com.social_navigator_ar.digest.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Форма создания/редактирования мероприятия и первого типа билета.
 */
public class OrganizerEventForm {

    @NotBlank(message = "Укажите название мероприятия")
    @Size(max = 255, message = "Название слишком длинное")
    private String title;

    @Size(max = 4000, message = "Описание слишком длинное")
    private String description;

    @NotBlank(message = "Выберите категорию")
    private String category;

    @NotNull(message = "Укажите дату и время начала")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime startsAt;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime endsAt;

    private Long markerId;
    private String venueName;
    private String venueAddress;
    private Double venueLat;
    private Double venueLon;

    @Size(max = 500)
    private String coverUrl;

    @NotBlank(message = "Укажите название билета")
    private String ticketName = "Входной билет";

    @NotNull(message = "Укажите цену (0 — бесплатно)")
    @DecimalMin(value = "0.00", message = "Цена не может быть отрицательной")
    private BigDecimal price = BigDecimal.ZERO;

    @NotNull(message = "Укажите количество мест")
    @Min(value = 1, message = "Минимум 1 место")
    private Integer capacity = 50;

    @NotNull(message = "Укажите лимит билетов на заказ")
    @Min(value = 1, message = "Минимум 1 билет на заказ")
    private Integer maxPerOrder = 5;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime saleStart;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime saleEnd;

    // Геттеры и сеттеры
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public LocalDateTime getStartsAt() { return startsAt; }
    public void setStartsAt(LocalDateTime startsAt) { this.startsAt = startsAt; }
    public LocalDateTime getEndsAt() { return endsAt; }
    public void setEndsAt(LocalDateTime endsAt) { this.endsAt = endsAt; }
    public Long getMarkerId() { return markerId; }
    public void setMarkerId(Long markerId) { this.markerId = markerId; }
    public String getVenueName() { return venueName; }
    public void setVenueName(String venueName) { this.venueName = venueName; }
    public String getVenueAddress() { return venueAddress; }
    public void setVenueAddress(String venueAddress) { this.venueAddress = venueAddress; }
    public Double getVenueLat() { return venueLat; }
    public void setVenueLat(Double venueLat) { this.venueLat = venueLat; }
    public Double getVenueLon() { return venueLon; }
    public void setVenueLon(Double venueLon) { this.venueLon = venueLon; }
    public String getCoverUrl() { return coverUrl; }
    public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }
    public String getTicketName() { return ticketName; }
    public void setTicketName(String ticketName) { this.ticketName = ticketName; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public Integer getMaxPerOrder() { return maxPerOrder; }
    public void setMaxPerOrder(Integer maxPerOrder) { this.maxPerOrder = maxPerOrder; }
    public LocalDateTime getSaleStart() { return saleStart; }
    public void setSaleStart(LocalDateTime saleStart) { this.saleStart = saleStart; }
    public LocalDateTime getSaleEnd() { return saleEnd; }
    public void setSaleEnd(LocalDateTime saleEnd) { this.saleEnd = saleEnd; }
}
