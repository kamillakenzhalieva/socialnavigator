package com.social_navigator_ar.digest.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Настройки микросервиса дайджеста. Значения по умолчанию заданы в application.properties.
 */
@Component
@ConfigurationProperties(prefix = "digest")
public class DigestProperties {

    /** Имя cookie общей сессии основного сервиса. */
    private String sessionCookieName = "SESSION";

    private final Commission commission = new Commission();
    private final Order order = new Order();
    private final Payment payment = new Payment();
    private final Main main = new Main();

    public String getSessionCookieName() {
        return sessionCookieName;
    }

    public void setSessionCookieName(String sessionCookieName) {
        this.sessionCookieName = sessionCookieName;
    }

    public Commission getCommission() {
        return commission;
    }

    public Order getOrder() {
        return order;
    }

    public Payment getPayment() {
        return payment;
    }

    public Main getMain() {
        return main;
    }

    /** Ставка комиссии сайта (3% по умолчанию). */
    public static class Commission {
        private BigDecimal rate = new BigDecimal("0.03");

        public BigDecimal getRate() {
            return rate;
        }

        public void setRate(BigDecimal rate) {
            this.rate = rate;
        }
    }

    /** Настройки брони заказа. */
    public static class Order {
        private int holdMinutes = 15;

        public int getHoldMinutes() {
            return holdMinutes;
        }

        public void setHoldMinutes(int holdMinutes) {
            this.holdMinutes = holdMinutes;
        }
    }

    /** Настройки оплаты. */
    public static class Payment {
        private String provider = "demo";
        private String returnUrl = "http://localhost:8087/digest/my-tickets";

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public String getReturnUrl() {
            return returnUrl;
        }

        public void setReturnUrl(String returnUrl) {
            this.returnUrl = returnUrl;
        }
    }

    /** Ссылки на основной сервис. */
    public static class Main {
        private String baseUrl = "";
        private int port = 8086;

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public int getPort() {
            return port;
        }

        public void setPort(int port) {
            this.port = port;
        }

        public String baseUrlFor(HttpServletRequest request) {
            if (baseUrl != null && !baseUrl.isBlank()) {
                return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
            }
            // Через шлюз Host = localhost:8080 (PreserveHostHeader) — ведём на тот же origin.
            // Прямой заход на :8087 — Host оканчивается на :8087, тогда используем настроенный порт основного сервиса.
            String hostHeader = request.getHeader("Host");
            if (hostHeader != null && !hostHeader.isBlank() && !hostHeader.toLowerCase().endsWith(":8087")) {
                return request.getScheme() + "://" + hostHeader;
            }
            String host = request.getServerName();
            if (host.contains(":") && !host.startsWith("[")) {
                host = "[" + host + "]";
            }
            return request.getScheme() + "://" + host + ":" + port;
        }
    }
}
