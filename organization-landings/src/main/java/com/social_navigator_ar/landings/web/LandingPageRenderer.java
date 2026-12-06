package com.social_navigator_ar.landings.web;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.util.HtmlUtils;
import java.util.UUID;
import java.util.function.Function;

final class LandingPageRenderer {
    private final StringBuilder html = new StringBuilder();
    private final Function<UUID, String> mediaUrl;

    private LandingPageRenderer(Function<UUID, String> mediaUrl) {
        this.mediaUrl = mediaUrl;
    }

    static String render(JsonNode document, Function<UUID, String> mediaUrl) {
        return new LandingPageRenderer(mediaUrl).page(document);
    }

    private static String esc(String value) { return HtmlUtils.htmlEscape(value); }

    private static String option(JsonNode value, String fallback, String... allowed) {
        for (String candidate : allowed) if (candidate.equals(value.asText())) return candidate;
        return fallback;
    }

    private String page(JsonNode document) {
        String title = "Информационная страница", description = "";
        for (JsonNode b : document.path("blocks")) {
            if (b.path("visible").asBoolean() && "hero".equals(b.path("type").asText())) {
                title = b.path("data").path("title").asText(title);
                description = b.path("data").path("subtitle").asText();
                break;
            }
        }
        String theme = switch (document.path("theme").asText()) {
            case "warm" -> "#af5826";
            case "teal" -> "#067b88";
            case "violet" -> "#663dbd";
            case "graphite" -> "#414956";
            default -> "#2462e2";
        };
        String accent = document.path("accent").asText();
        if (!accent.matches("#[0-9a-fA-F]{6}")) accent = theme;
        String radius = switch (document.path("radius").asText()) {
            case "sharp" -> "2px";
            case "pill" -> "36px";
            default -> "18px";
        };
        html.append("<!doctype html><html lang='ru'><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>")
            .append(esc(title)).append("</title><meta name='description' content='").append(esc(description))
            .append("'><meta property='og:title' content='").append(esc(title))
            .append("'><meta property='og:description' content='").append(esc(description))
            .append("'><link rel='stylesheet' href='/pages/assets/sections.css'></head><body style='--theme:")
            .append(theme).append(";--accent:").append(accent).append(";--radius:").append(radius).append("'><main>");
        int index = 0;
        for (JsonNode b : document.path("blocks")) if (b.path("visible").asBoolean()) section(b, index++);
        return html.append("</main></body></html>").toString();
    }

    private void section(JsonNode block, int index) {
        JsonNode d = block.path("data");
        String type = block.path("type").asText();
        boolean hero = type.equals("hero");
        String layout = option(block.path("layout"), "variant-1", "variant-2", "variant-3");
        String bg = option(block.path("background"), hero ? "gradient" : "white", "white", "tint", "dark", "gradient", "image");
        String space = option(block.path("spacing"), "normal", "compact", "spacious");
        html.append("<section class='").append(esc(type)).append(" ").append(layout).append(" bg-")
            .append(bg).append(" pad-").append(space).append("'>");
        if (bg.equals("image")) image(d, "backgroundMediaId", "backdrop");
        if (hero && !layout.equals("variant-2") && (!bg.equals("image") || d.path("backgroundMediaId").asText().isBlank())) image(d, "coverMediaId", "backdrop");
        html.append("<div class='copy'>");
        if (hero) image(d, "logoMediaId", "logo");
        tag(d, "tags", "small");
        tag(d, "title", hero ? "h1" : "h2");
        tag(d, "subtitle", "p");
        tag(d, "text", type.equals("quote") && layout.equals("variant-1") ? "blockquote" : "p");
        tag(d, "mission", "blockquote");
        tag(d, "author", "cite");
        for (String field : new String[]{"address","contactPhone","contactEmail"}) tag(d, field, "p");
        link(d, "websiteUrl", "Сайт");
        link(d, "socialUrl", "Социальная сеть");
        link(d, "buttonUrl", d.path("buttonLabel").asText("Связаться"));
        html.append("</div>");
        if (hero && layout.equals("variant-2")) image(d, "coverMediaId", "feature");
        if (type.equals("about")) image(d, "photoMediaId", "feature");
        tag(d, "hours", "aside");
        JsonNode items = d.path("items");
        if (items.isArray() && !items.isEmpty()) {
            boolean focus = type.equals("gallery") && layout.equals("variant-2");
            html.append("<div class='cards'>");
            int number = 0;
            for (JsonNode item : items) {
                if (focus) {
                    String choice = "photo-" + index + "-" + number;
                    html.append("<input type='radio' name='gallery-").append(index).append("' id='").append(choice)
                        .append("'").append(number == 0 ? " checked" : "").append("><figure>");
                    image(item, "mediaId", "focus-photo");
                    tag(item, "caption", "figcaption");
                    html.append("</figure><label for='").append(choice).append("' aria-label='Фото ").append(number+1).append("'>");
                    image(item, "mediaId", "thumb");
                    html.append("</label>");
                } else if (type.equals("faq") && layout.equals("variant-1")) {
                    html.append("<details>");
                    tag(item, "title", "summary");
                    tag(item, "description", "p");
                    html.append("</details>");
                } else {
                    html.append("<article>");
                    if (type.equals("methods") && layout.equals("variant-2")) html.append("<small>").append(number+1).append("</small>");
                    image(item, "photoMediaId", "photo");
                    image(item, "mediaId", "photo");
                    for (String key : new String[]{"title","name"}) tag(item,key,"h3");
                    for (String key : new String[]{"description","qualification","education","specialty","role","caption"}) tag(item,key,"p");
                    for (String key : new String[]{"age","format","experience","condition"}) tag(item,key,"small");
                    String price = switch (item.path("provisionType").asText()) {
                        case "FREE" -> "Бесплатно";
                        case "CERTIFICATE" -> "По сертификату";
                        case "PAID" -> item.path("price").asText().isBlank() ? "Платно" : item.path("price").asText() + " ₽";
                        case "ON_REQUEST" -> "По запросу";
                        default -> "";
                    };
                    if (!price.isEmpty()) html.append("<small>").append(esc(price)).append("</small>");
                    html.append("</article>");
                }
                number++;
            }
            html.append("</div>");
        }
        html.append("</section>");
    }

    private void tag(JsonNode data, String field, String tag) {
        String value = data.path(field).asText("");
        if (!value.isBlank()) html.append("<").append(tag).append(">").append(esc(value)).append("</").append(tag).append(">");
    }

    private void image(JsonNode data, String field, String css) {
        String value = data.path(field).asText();
        if (value.isBlank()) return;
        try {
            String url = mediaUrl.apply(UUID.fromString(value));
            html.append("<img class='").append(css).append("' src='").append(esc(url)).append("' alt=''>");
        } catch (IllegalArgumentException ignored) { /* Skip invalid references in legacy revisions. */ }
    }

    private void link(JsonNode data, String field, String label) {
        String url = data.path(field).asText();
        if (url.startsWith("https://") || url.startsWith("http://")) {
            html.append("<a href='").append(esc(url)).append("' target='_blank' rel='noopener noreferrer'>")
                .append(esc(label)).append(" ↗</a>");
        }
    }
}
