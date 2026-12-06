package com.social_navigator_ar.admin.config;

import com.social_navigator_ar.admin.model.Login;
import com.social_navigator_ar.admin.repository.LoginRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.Comparator;

/**
 * Если в системе ещё нет супер-администратора, им становится администратор с наименьшим id.
 * (Перенесено из прежнего DataInitializer; тестовые анкеты, которые он создавал, больше не нужны —
 * заявки теперь приходят от пользователей через личные кабинеты.)
 * Требует, чтобы основной сервис уже был запущен хотя бы раз: он создаёт таблицы и колонки users.
 */
@Component
public class SuperAdminBootstrap implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrap.class);
    private final LoginRepository loginRepository;

    public SuperAdminBootstrap(LoginRepository loginRepository) {
        this.loginRepository = loginRepository;
    }

    @Override
    public void run(String... args) {
        try {
            if (loginRepository.countBySuperAdminTrue() > 0) return;
            loginRepository.findByIsAdminTrue().stream().min(Comparator.comparing(Login::getId)).ifPresent(admin -> {
                admin.setSuperAdmin(true);
                loginRepository.save(admin);
                log.info("Автоматически назначен супер-администратор: {}", admin.getEmail());
            });
        } catch (Exception e) {
            log.warn("Не удалось проверить супер-администратора (основной сервис уже запускался? таблица users создана?): {}", e.getMessage());
        }
    }
}
