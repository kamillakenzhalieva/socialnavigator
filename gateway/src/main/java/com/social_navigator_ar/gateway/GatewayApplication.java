package com.social_navigator_ar.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Шлюз (reverse proxy). Браузер ходит только на порт 8080, а шлюз раздаёт запросы сервисам по пути.
 * Благодаря одному origin работают общая сессия SESSION и CSRF без CORS (см. ADMIN-VERIFICATION-API.md).
 * Шлюз ничего не знает о логине, сессиях и CSRF: он только проксирует, cookie и заголовки проходят как есть.
 */
@SpringBootApplication
public class GatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
