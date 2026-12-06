package com.social_navigator_ar.digest.domain;

import com.social_navigator_ar.digest.domain.enums.EventCategory;
import com.social_navigator_ar.digest.domain.enums.EventStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Мероприятие. Хранится в схеме digest общей БД.
 * На ссылки основного сервиса (organizer_user_id, provider_profile_id, marker_id)
 * внешних ключей нет — это значения-ссылки, их валидирует приложение.
 * Площадка копируется снимком (venue_*), чтобы правки точки на карте не ломали билеты.
 */
@Entity
@Table(name = "event")
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organizer_user_id", nullable = false)
    private Long organizerUserId;

    @Column(name = "provider_profile_id")
    private Long providerProfileId;

    @Column(name = "organizer_name", length = 255)
    private String organizerName;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(length = 4000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private EventCategory category;

    @Column(name = "starts_at", nullable = false)
    private LocalDateTime startsAt;

    @Column(name = "ends_at")
    private LocalDateTime endsAt;

    @Column(name = "marker_id")
    private Long markerId;

    @Column(name = "venue_name", length = 255)
    private String venueName;

    @Column(name = "venue_address", length = 255)
    private String venueAddress;

    @Column(name = "venue_lat")
    private Double venueLat;

    @Column(name = "venue_lon")
    private Double venueLon;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EventStatus status = EventStatus.DRAFT;

    @Column(name = "cover_url", length = 500)
    private String coverUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("id ASC")
    private List<TicketType> ticketTypes = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (status == null) {
            status = EventStatus.DRAFT;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public void addTicketType(TicketType ticketType) {
        ticketType.setEvent(this);
        this.ticketTypes.add(ticketType);
    }

    /** Итоговый остаток мест по всем типам билетов. */
    public int totalRemaining() {
        return ticketTypes.stream().mapToInt(TicketType::remaining).sum();
    }

    /** Итоговая вместимость по всем типам билетов. */
    public int totalCapacity() {
        return ticketTypes.stream().mapToInt(TicketType::getCapacity).sum();
    }

    /** Есть ли у события хотя бы один бесплатный тип билета. */
    public boolean hasFreeTicket() {
        return ticketTypes.stream().anyMatch(TicketType::isFree);
    }

    /** Минимальная цена среди типов билетов (для карточки). */
    public BigDecimal minPrice() {
        return ticketTypes.stream()
                .map(TicketType::getPrice)
                .min(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
    }

    // Геттеры и сеттеры
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizerUserId() { return organizerUserId; }
    public void setOrganizerUserId(Long organizerUserId) { this.organizerUserId = organizerUserId; }
    public Long getProviderProfileId() { return providerProfileId; }
    public void setProviderProfileId(Long providerProfileId) { this.providerProfileId = providerProfileId; }
    public String getOrganizerName() { return organizerName; }
    public void setOrganizerName(String organizerName) { this.organizerName = organizerName; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public EventCategory getCategory() { return category; }
    public void setCategory(EventCategory category) { this.category = category; }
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
    public EventStatus getStatus() { return status; }
    public void setStatus(EventStatus status) { this.status = status; }
    public String getCoverUrl() { return coverUrl; }
    public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public List<TicketType> getTicketTypes() { return ticketTypes; }
    public void setTicketTypes(List<TicketType> ticketTypes) { this.ticketTypes = ticketTypes; }
}
