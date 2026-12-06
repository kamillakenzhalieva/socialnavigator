package com.social_navigator_ar.demo.model; // Или ваш выбранный пакет для сущностей

import com.social_navigator_ar.demo.model.enums.AccountType;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "users") // Убедитесь, что это соответствует вашей существующей таблице users
public class Login {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Column(name = "is_admin", nullable = false, columnDefinition = "boolean default false") // Убедитесь, что имя столбца соответствует БД, если он существует
    private boolean isAdmin = false;

    // Тип аккаунта: PARENT / ORGANIZATION / SPECIALIST.
    // columnDefinition с default задаёт значение для уже существующих строк при ddl-auto=update.
    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 20,
            columnDefinition = "varchar(20) default 'PARENT'")
    private AccountType accountType = AccountType.PARENT;


    // ---- Поля администрирования (добавлены при объединении с админ-сервисом) ----
    // Супер-администратор: управляет списком администраторов в admin-service.
    @Column(name = "is_super_admin", nullable = false, columnDefinition = "boolean default false")
    private boolean superAdmin = false;

    // Верификация нового пользователя звонком администратора.
    // false — пользователь зарегистрировался, но администратор ещё не позвонил; войти нельзя.
    // default true — чтобы все уже существующие пользователи остались подтверждёнными.
    @Column(name = "verified", nullable = false, columnDefinition = "boolean default true")
    private boolean verified = true;

    @Column(name = "verification_claimed_by")
    private Long verificationClaimedBy;

    @Column(name = "verification_claimed_at")
    private LocalDateTime verificationClaimedAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "verified_by", length = 120)
    private String verifiedBy;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() { if (createdAt == null) createdAt = LocalDateTime.now(); }

    // Геттеры и сеттеры
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public boolean isAdmin() { return isAdmin; }
    public void setAdmin(boolean admin) { isAdmin = admin; }
    public AccountType getAccountType() { return accountType; }
    public void setAccountType(AccountType accountType) { this.accountType = accountType; }
    public boolean isSuperAdmin() { return superAdmin; }
    public void setSuperAdmin(boolean superAdmin) { this.superAdmin = superAdmin; }
    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
    public Long getVerificationClaimedBy() { return verificationClaimedBy; }
    public void setVerificationClaimedBy(Long v) { this.verificationClaimedBy = v; }
    public LocalDateTime getVerificationClaimedAt() { return verificationClaimedAt; }
    public void setVerificationClaimedAt(LocalDateTime v) { this.verificationClaimedAt = v; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(String verifiedBy) { this.verifiedBy = verifiedBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}