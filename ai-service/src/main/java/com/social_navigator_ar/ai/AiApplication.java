package com.social_navigator_ar.ai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Микросервис ИИ: чат-бот на базе знаний сайта и страница «Помощь». Порт 8090. */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class AiApplication {
    public static void main(String[] args) {
        SpringApplication.run(AiApplication.class, args);
    }
}
