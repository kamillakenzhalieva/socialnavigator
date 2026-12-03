package com.social_navigator_ar.digest.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Генератор кодов билетов. Формат: EVT-XXXX-XXXX-XXXX (без похожих символов).
 */
@Component
public class TicketCodeGenerator {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int GROUPS = 3;
    private static final int GROUP_SIZE = 4;

    private final SecureRandom random = new SecureRandom();

    public String generate() {
        StringBuilder sb = new StringBuilder("EVT");
        for (int g = 0; g < GROUPS; g++) {
            sb.append('-');
            for (int i = 0; i < GROUP_SIZE; i++) {
                sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
        }
        return sb.toString();
    }
}
