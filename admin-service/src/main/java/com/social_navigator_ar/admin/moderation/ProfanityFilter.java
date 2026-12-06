package com.social_navigator_ar.admin.moderation;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Фильтр нецензурной лексики. Матчит корни как отдельные слова с учётом словоформ.
 * Подсвечивает позиции (start, end) в исходном тексте — для подсветки/замены в UI.
 */
@Service
public class ProfanityFilter {

    /** Корни (нижний регистр, «ё» приведена к «е» перед матчингом). */
    private static final List<String> STEMS = List.of(
            "хуй", "хуя", "хую", "хуе", "хуё",
            "пизд",
            "бляд", "блят",
            "ебат", "ебал", "ебан", "ебуч", "ебну", "ебет", "ебут", "ебись", "ебуч", "ебок", "ебля",
            "ёб", "йоб",
            "сука", "суки", "суке", "суку", "сукой", "сучар",
            "муд", "муда", "муди",
            "пидор", "пидар", "пидр",
            "залуп",
            "долбо", "долба",
            "говн",
            "срак", "срать", "срут",
            "дроч", "дрочит", "дрочил",
            "манда", "манду",
            "шлюх",
            "гандон", "гондон",
            "уеб", "уёб",
            "хер", "херн",
            "жоп", "жопу", "жопе", "жопой"
    );

    /** Регэксп на «границы слова»: слева/справа не должно быть букв или цифр. */
    private static final String WORD_BOUNDARY_L = "(?<![\\p{L}\\d])";
    private static final String WORD_BOUNDARY_R = "(?![\\p{L}\\d])";

    private final Pattern pattern;

    public ProfanityFilter() {
        // Один общий regex: (корень)[а-я]* — позволяет ловить словоформы (хуйня, пиздец, блядский…)
        StringBuilder sb = new StringBuilder(WORD_BOUNDARY_L);
        sb.append("(");
        for (int i = 0; i < STEMS.size(); i++) {
            if (i > 0) sb.append("|");
            sb.append(Pattern.quote(STEMS.get(i)));
        }
        sb.append(")");
        sb.append("[а-я]*");
        sb.append(WORD_BOUNDARY_R);
        this.pattern = Pattern.compile(sb.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    /** Приводим текст к нижнему регистру и ё→е, чтобы матчить по исходной длине (замена 1:1). */
    private static String normalize(String s) {
        return s.toLowerCase(Locale.ROOT).replace('ё', 'е');
    }

    /**
     * Возвращает список найденных матчей в порядке позиций: (start, end) — индексы в ИСХОДНОЙ строке
     * (длина совпадает с нормализованной, т.к. замена регистра/ё не меняет длину).
     */
    public List<Match> findMatches(String text) {
        List<Match> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        String norm = normalize(text);
        Matcher m = pattern.matcher(norm);
        while (m.find()) {
            out.add(new Match(m.start(), m.end(), text.substring(m.start(), m.end())));
        }
        return out;
    }

    public boolean hasProfanity(String text) {
        if (text == null || text.isEmpty()) return false;
        return pattern.matcher(normalize(text)).find();
    }

    /** Заменяет каждую букву найденного слова на '*', сохраняя исходную длину. */
    public String censor(String text) {
        if (text == null || text.isEmpty()) return text;
        List<Match> matches = findMatches(text);
        if (matches.isEmpty()) return text;
        StringBuilder sb = new StringBuilder(text);
        for (Match m : matches) {
            for (int i = m.start; i < m.end; i++) sb.setCharAt(i, '*');
        }
        return sb.toString();
    }

    /** Множество найденных «плохих» слов (уникальных, в нижнем регистре) — для отладки/логов. */
    public Set<String> findWords(String text) {
        Set<String> out = new LinkedHashSet<>();
        for (Match m : findMatches(text)) out.add(normalize(m.word));
        return out;
    }

    /** Совпадение: индексы [start, end) в исходной строке + само слово как оно было в тексте. */
    public record Match(int start, int end, String word) { }
}