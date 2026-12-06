package com.social_navigator_ar.admin.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Словарь каталогов Профи.ру: человеческие названия вместо кусков адреса («logoped» → «Каталог логопедов»).
 * Используется на странице импорта (выбор каталога для ручного запуска), в ходе работы парсера и в отчёте.
 * Нового каталога в словаре нет — название строится из адреса, чтобы ничего не ломалось.
 */
public final class ProfiCatalogs {

    private ProfiCatalogs() { }

    /** key — идентификатор для кнопки выбора, title — как показываем человеку, url — адрес каталога. */
    public record Catalog(String key, String title, String url) { }

    private static final Map<String, String> TITLES = Map.ofEntries(
            Map.entry("psihologia", "Каталог психологов"),
            Map.entry("psihologiya", "Каталог психологов"),
            Map.entry("psiholog", "Каталог психологов"),
            Map.entry("detskaya-psihologiya", "Каталог детских психологов"),
            Map.entry("neyropsihologiya", "Каталог нейропсихологов"),
            Map.entry("psihologi-dlya-vzroslyh", "Каталог психологов для взрослых"),
            Map.entry("logoped", "Каталог логопедов"),
            Map.entry("defektologia", "Каталог дефектологов"),
            Map.entry("defektolog", "Каталог дефектологов"),
            Map.entry("preschool", "Каталог дошкольного образования"),
            Map.entry("pedagogika", "Каталог педагогов"),
            Map.entry("sport", "Каталог спортивных тренеров"),
            Map.entry("sidelka", "Каталог сиделок"),
            Map.entry("jurist", "Каталог юристов")
    );

    /** Последний сегмент адреса: …/repetitor/logoped/?x=1 → logoped. */
    public static String slugOf(String url) {
        if (url == null) return "";
        String path = url.replaceAll("[?#].*$", "").replaceAll("/+$", "");
        int i = path.lastIndexOf('/');
        return i < 0 ? path : path.substring(i + 1);
    }

    public static String title(String url) {
        String slug = slugOf(url);
        String t = TITLES.get(slug);
        return t != null ? t : "Каталог «" + slug + "»";
    }

    /** Каталоги из настроек в порядке списка. Если два адреса дают одинаковый ключ — добавляется номер. */
    public static List<Catalog> of(List<String> urls) {
        List<Catalog> out = new ArrayList<>();
        if (urls == null) return out;
        for (String u : urls) {
            if (u == null || u.isBlank()) continue;
            String key = slugOf(u);
            final String k0 = key;
            if (out.stream().anyMatch(c -> c.key().equals(k0))) key = key + "-" + (out.size() + 1);
            out.add(new Catalog(key, title(u), u));
        }
        return out;
    }

    public static Optional<Catalog> find(List<String> urls, String key) {
        if (key == null) return Optional.empty();
        return of(urls).stream().filter(c -> c.key().equals(key)).findFirst();
    }
}
