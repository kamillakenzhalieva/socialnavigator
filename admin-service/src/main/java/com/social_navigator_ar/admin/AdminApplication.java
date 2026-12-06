package com.social_navigator_ar.admin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Микросервис администрирования. Порт 8089. Вход и роли — общие с основным сервисом (cookie SESSION). */
@SpringBootApplication
public class AdminApplication {
    public static void main(String[] args) {
        SpringApplication.run(AdminApplication.class, args);
    }
}
