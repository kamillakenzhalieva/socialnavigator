package com.social_navigator_ar.admin.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;

@Entity
@Table(name = "markers", schema = "public")
public class Marker {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Название обязательно")
    @Size(max = 255, message = "Название слишком длинное")
    private String name;

    @Size(max = 255, message = "Адрес слишком длинный")
    private String address;

    @NotNull(message = "Широта обязательна")
    @DecimalMin(value = "-90.0", message = "Широта должна быть ≥ -90")
    @DecimalMax(value = "90.0", message = "Широта должна быть ≤ 90")
    private Double latitude;

    @NotNull(message = "Долгота обязательна")
    @DecimalMin(value = "-180.0", message = "Долгота должна быть ≥ -180")
    @DecimalMax(value = "180.0", message = "Долгота должна быть ≤ 180")
    private Double longitude;

    @Size(max = 255, message = "Категория/Диагноз слишком длинный")
    private String diagnosis;

    @Size(max = 20, message = "Некорректный формат возрастной категории")
    private String age;

    @Size(max = 20, message = "Некорректный формат телефона")
    private String phone;

    @Email(message = "Некорректный адрес электронной почты")
    @Size(max = 100, message = "Email слишком длинный")
    private String email;

    private String imageUrl;

    // Несколько фото организации (карусель на карточке). imageUrl остаётся «главным» фото и для профилей поставщиков.
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "marker_images", schema = "public", joinColumns = @JoinColumn(name = "marker_id"))
    @Column(name = "image_url", length = 500)
    @OrderColumn(name = "image_order")
    private java.util.List<String> imageUrls = new java.util.ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "marker_image_thumbnails", schema = "public", joinColumns = @JoinColumn(name = "marker_id"))
    @Column(name = "thumbnail_url", length = 500)
    @OrderColumn(name = "image_order")
    private java.util.List<String> thumbnailUrls = new java.util.ArrayList<>();

    private int views = 0;

    // Публикуется ли маркер на карте. Созданные админом маркеры по умолчанию опубликованы.
    // Значение по умолчанию задано для существующих строк при ddl-auto=update.
    @Column(name = "published", nullable = false, columnDefinition = "boolean default true")
    private boolean published = true;

<<<<<<< Updated upstream
=======
    /** Отметка «проверено командой экспертов» (ставит администратор вручную). */
    @Column(name = "expert_verified", nullable = false, columnDefinition = "boolean default false")
    private boolean expertVerified = false;

>>>>>>> Stashed changes
    // Создана ли точка поставщиком услуг (true) или администратором как свободная (false).
    // Нужно, чтобы при отклонении заявки свободная точка админа возвращалась на карту.
    @Column(name = "created_by_provider", nullable = false, columnDefinition = "boolean default false")
    private boolean createdByProvider = false;

    // Геттеры и сеттеры
    public Long getId() {return id;}
    public void setId(Long id) {this.id = id;}
    public String getName() {return name;}
    public void setName(String name) {this.name = name;}
    public String getAddress() {return address;}
    public void setAddress(String address) {this.address = address;}
    public Double getLatitude() {return latitude;}
    public void setLatitude(Double latitude) {this.latitude = latitude;}
    public Double getLongitude() {return longitude;}
    public void setLongitude(Double longitude) {this.longitude = longitude;}
    public String getDiagnosis() {return diagnosis;}
    public void setDiagnosis(String diagnosis) {this.diagnosis = diagnosis;}
    public String getAge() {return age;}
    public void setAge(String age) {this.age = age;}
    public String getImageUrl() {return imageUrl;}
    public void setImageUrl(String imageUrl) {this.imageUrl = imageUrl;}
    public int getViews() {return views;}
    public void setViews(int views) {this.views = views;}
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
<<<<<<< Updated upstream
=======
    public boolean isExpertVerified() { return expertVerified; }
    public void setExpertVerified(boolean expertVerified) { this.expertVerified = expertVerified; }

>>>>>>> Stashed changes
    public boolean isPublished() { return published; }
    public void setPublished(boolean published) { this.published = published; }
    public boolean isCreatedByProvider() { return createdByProvider; }
    public void setCreatedByProvider(boolean createdByProvider) { this.createdByProvider = createdByProvider; }

    // Конструкторы
    public Marker() {}

    public Marker(String name, String address, Double latitude, Double longitude, String diagnosis, String age) {
        this.name = name;
        this.address = address;
        this.latitude = latitude;
        this.longitude = longitude;
        this.diagnosis = diagnosis;
        this.age = age;
    }

    public Marker(String name, String address, Double latitude, Double longitude, String diagnosis, String age, String imageUrl) {
        this.name = name;
        this.address = address;
        this.latitude = latitude;
        this.longitude = longitude;
        this.diagnosis = diagnosis;
        this.age = age;
        this.imageUrl = imageUrl;
    }

    public Marker(String name, String address, Double latitude, Double longitude, String diagnosis, String age, String imageUrl, int views) {
        this.name = name;
        this.address = address;
        this.latitude = latitude;
        this.longitude = longitude;
        this.diagnosis = diagnosis;
        this.age = age;
        this.imageUrl = imageUrl;
        this.views = views;
    }

    public java.util.List<String> getImageUrls() { return imageUrls; }
    public void setImageUrls(java.util.List<String> imageUrls) {
        this.imageUrls = imageUrls != null ? imageUrls : new java.util.ArrayList<>();
        if (!this.imageUrls.isEmpty()) {
            this.imageUrl = this.imageUrls.get(0);
        }
    }
    public java.util.List<String> getThumbnailUrls() { return thumbnailUrls; }
    public void setThumbnailUrls(java.util.List<String> thumbnailUrls) {
        this.thumbnailUrls = thumbnailUrls != null ? thumbnailUrls : new java.util.ArrayList<>();
    }
}
