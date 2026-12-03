package com.social_navigator_ar.digest;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DigestApplication {
    public static void main(String[] args) {
        SpringApplication.run(DigestApplication.class, args);
    }
}
