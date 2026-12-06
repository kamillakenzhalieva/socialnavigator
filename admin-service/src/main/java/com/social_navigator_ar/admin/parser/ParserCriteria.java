package com.social_navigator_ar.admin.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * КРИТЕРИИ ОТБОРА (версия 2). Всё, что определяет «кто нам подходит», — в этом файле.
 *
 * Сервис помогает взрослым и детям с ОВЗ и ментальными особенностями, поэтому:
 *
 *  • ПСИХОЛОГИ — берём как есть (считаем, что психологи работают с ментальными особенностями):
 *    достаточно, чтобы специальность была указана в заголовке/самоописании.
 *
 *  • ВСЕ ОСТАЛЬНЫЕ (образование, медицина, право, соцпомощь, коммерческие услуги) —
 *    только если В РЕЗЮМЕ ХОТЯ БЫ ГДЕ-ТО есть «сильный маркер»: упоминание ОВЗ, инклюзии,
 *    инвалидности, РАС, ДЦП, ЗПР, синдрома Дауна, аутизма и т.п. (см. STRONG_MARKERS).
 *    Нет маркера — карточка отсеивается, даже если специальность подходящая.
 *
 * Категории (code) совпадают с фильтрами «Тип услуги» на карте сайта.
 */
public final class ParserCriteria {

    private ParserCriteria() { }

    /** requiresTargetMention=false только у психологов. */
    public record Group(String code, String title, boolean requiresTargetMention, List<String> specialties) { }

    /**
     * Результат оценки по правилам.
     * reason — почему карточка отсеяна (для отладки; пишется в базу).
     */
    public record RuleResult(String category, int score, int strongHits, boolean autoPass, String reason) {
        public static final String GRAY_REASON = "серая зона: решает ИИ";

        public RuleResult(String category, int score, int strongHits, boolean autoPass) {
            this(category, score, strongHits, autoPass, null);
        }

        /** Сильных маркеров нет, но есть слабые: без ИИ такая карточка не пройдёт порог. */
        public boolean grayZone() { return GRAY_REASON.equals(reason); }
    }

    // =====================================================================================
    //  ПЕРЕЧЕНЬ СПЕЦИАЛИСТОВ (корни слов, нижний регистр, "ё" -> "е"). Дополняйте свободно.
    // =====================================================================================
    public static final List<Group> GROUPS = List.of(

            new Group("psychological", "Психологические услуги", false, List.of(
                    "психолог", "клинический психолог", "детский психолог", "нейропсихолог",
                    "психотерапевт", "семейный психолог", "перинатальный психолог", "кризисный психолог",
                    "арт-терапевт", "арт-терапи", "песочная терапи", "сказкотерапи", "телесно-ориентирован",
                    "гештальт", "когнитивно-поведенческ", "супервизор", "психоаналитик", "психокоррекц")),

            new Group("educational", "Образовательные услуги", true, List.of(
                    "логопед", "учитель-логопед", "логопед-дефектолог", "афазиолог", "дефектолог",
                    "олигофренопедагог", "тифлопедагог", "сурдопедагог", "специальный педагог",
                    "коррекционный педагог", "педагог-дефектолог", "лекотек", "тьютор",
                    "аба-терапевт", "аба терапи", "aba-терапевт", "aba терапи", "аба-специалист",
                    "нейропедагог", "нейрокоррекц", "нейрогимнастик", "кинезиолог", "сенсорная интеграц",
                    "альтернативная коммуникац", "pecs", "логоритмик", "ресурсный класс", "ассистент учителя",
                    "инклюзивный педагог", "педагог доп", "учитель начальных классов", "учитель-предметник",
                    "воспитатель коррекцион", "музыкальный руководитель", "специалист по раннему развитию",
                    "раннее развитие", "подготовка к школе", "развитие речи", "постановка звуков",
                    "сурдопереводчик", "переводчик жестов", "тифлопереводчик", "брайль",
                    "специалист по жизненным навыкам", "социальные навыки", "профориентолог", "репетитор")),

            new Group("medical", "Медицинские услуги", true, List.of(
                    "детский невролог", "невролог", "нейрофизиолог", "психиатр", "детский психиатр", "эпилептолог",
                    "реабилитолог", "нейрореабилитолог", "врач лфк", "инструктор лфк", "лфк", "физический терапевт",
                    "кинезитерапевт", "эрготерапевт", "бобат", "войта", "массажист", "детский массаж",
                    "мануальный терапевт", "остеопат", "ортопед", "педиатр", "генетик", "сурдолог", "тифлолог",
                    "офтальмолог", "окулист", "отоларинголог", "стоматолог", "нутрициолог", "диетолог",
                    "медицинская сестра", "медсестра", "ботулинотерапи", "сенсорная комната")),

            new Group("legal", "Юридические услуги", true, List.of(
                    "юрист", "адвокат", "юрисконсульт", "правовая помощь", "правовая консультац",
                    "оформление инвалидности", "мсэ", "ипра", "средства реабилитации", "тср",
                    "социальные выплаты", "соцвыплат", "пособи", "опека", "попечительств", "недееспособност",
                    "защита прав", "семейный юрист", "представитель в суде", "нотариус", "медиатор")),

            new Group("social", "Социальные услуги", true, List.of(
                    "социальный работник", "соцработник", "специалист по социальной работе", "социальный педагог",
                    "сопровождающий", "личный ассистент", "ассистент", "помощник для", "сиделк", "няня",
                    "кейс-менеджер", "куратор", "координатор", "волонтер", "волонтёр",
                    "сопровождаемое проживание", "сопровождаемое трудоустройство", "организатор досуга",
                    "специалист по трудоустройству", "консультант по социальн")),

            new Group("commercial", "Услуги на коммерческой основе", true, List.of(
                    "иппотерапи", "канистерапи", "музыкотерапи", "танцевально-двигательн", "адаптивная физкультура",
                    "адаптивный спорт", "адаптивного спорта", "тренер по адаптивн", "инструктор по плаванию",
                    "развивающая студия", "центр развития", "нейротренажер", "арт-студия", "театральная студия",
                    "хореограф", "тренер", "занятия для особых", "творческая студия", "мастер-класс"))
    );

    // =====================================================================================
    //  СИЛЬНЫЕ МАРКЕРЫ: «в резюме хотя бы где-то упоминается работа с ОВЗ / инклюзия / РАС / ДЦП…»
    //  Регулярные выражения по нормализованному тексту (нижний регистр, ё->е).
    //  Аббревиатуры (овз, рас, дцп…) ищутся ТОЛЬКО как отдельные слова, чтобы «рас» не совпало
    //  со словами «расписание», «рассказ» и т.п.
    // =====================================================================================
    private static final String ABBR = "(?<![\\p{L}\\d])(овз|рас|дцп|зпр|зрр|онр|тнр|сдвг|рда)(?![\\p{L}\\d])";

    private static final List<Pattern> STRONG_MARKERS = compile(
            ABBR,
            "ограниченн\\p{L}*\\s+возможност\\p{L}*",
            "ограничени\\p{L}*\\s+здоровья",
            "инклюзи\\p{L}*",
            "инвалид\\p{L}*",
            "особ\\p{L}*\\s+(дет\\p{L}*|ребен\\p{L}*|люд\\p{L}*|человек\\p{L}*|потребност\\p{L}*)",
            "особенност\\p{L}*\\s+развити\\p{L}*",
            "нарушени\\p{L}*\\s+развити\\p{L}*",
            "специальн\\p{L}*\\s+образовательн\\p{L}*\\s+потребност\\p{L}*",
            "аутизм\\p{L}*", "аутист\\p{L}*",
            "церебральн\\p{L}*\\s+паралич\\p{L}*",
            "синдром\\p{L}*\\s+даун\\p{L}*",
            "задержк\\p{L}*\\s+(психическ\\p{L}*|речев\\p{L}*|психо\\p{L}*)",
            "умственн\\p{L}*\\s+отстал\\p{L}*",
            "интеллектуальн\\p{L}*\\s+наруш\\p{L}*",
            "ментальн\\p{L}*\\s+(особенност\\p{L}*|наруш\\p{L}*|инвалид\\p{L}*)",
            "наруш\\p{L}*\\s+(слух\\p{L}*|зрени\\p{L}*|речи|опорно\\p{L}*)",
            "слабослышащ\\p{L}*", "слабовидящ\\p{L}*", "неслышащ\\p{L}*", "незрячих", "слепых", "глухих",
            "тугоухост\\p{L}*", "олигофрен\\p{L}*", "эпилепс\\p{L}*",
            "дислекси\\p{L}*", "дисграфи\\p{L}*", "дискалькули\\p{L}*", "алали\\p{L}*", "дизартри\\p{L}*",
            "афази\\p{L}*", "заикани\\p{L}*", "нейроотличн\\p{L}*",
            "лечебн\\p{L}*\\s+педагогик\\p{L}*",
            "ресурсн\\p{L}*\\s+класс\\p{L}*",
            "адаптированн\\p{L}*\\s+(образовательн\\p{L}*\\s+)?программ\\p{L}*",
            "сопровождаем\\p{L}*\\s+(проживани\\p{L}*|трудоустройств\\p{L}*)",
            "реабилитационн\\p{L}*\\s+центр\\p{L}*", "центр\\p{L}*\\s+реабилитации",
            "коррекционн\\p{L}*\\s+(школ\\p{L}*|класс\\p{L}*|учреждени\\p{L}*|центр\\p{L}*)",
            "школ\\p{L}*-интернат\\p{L}*",
            "нарушени\\p{L}*\\s+интеллект\\p{L}*",
            "аутистическ\\p{L}*");

    // =====================================================================================
    //  ПРАВИЛА ПО РАЗДЕЛАМ ПРОФИ.РУ  (ключ = последний сегмент адреса раздела)
    //    ROLE_OR_OVZ  — берём специалиста, если по самому профилю он нужной профессии (см. roleKey:
    //                   психолог / логопед / дефектолог); иначе (например, педагог, попавший в раздел
    //                   «Психология») — только при упоминании ОВЗ / инклюзии / РАС / ДЦП и т.п.
    //    REQUIRE_OVZ  — профессия не важна: нужен сильный маркер ОВЗ / инклюзии / РАС / ДЦП…
    //    SOCIAL_LEGAL — только «социальные» юристы: инвалидность, пособия, МСЭ, опека, пенсии…
    //  Раздела нет в списке (например "psihologia") — работает общее правило из evaluate().
    //  Чтобы поменять поведение раздела — замените слово в строке ниже.
    // =====================================================================================
    public enum Policy { DEFAULT, ROLE_OR_OVZ, REQUIRE_OVZ, SOCIAL_LEGAL }

    /**
     * roleKey — какая ПРОФЕССИЯ должна быть у человека, чтобы его брали без маркеров ОВЗ
     * (psych / logoped / defect). Нет такой профессии в самоописании или услугах — человек считается
     * педагогом/другим специалистом, и тогда нужны упоминания ОВЗ (как в REQUIRE_OVZ).
     */
    public record SectionRule(Policy policy, String category, String roleKey) { }

    private static final Map<String, Pattern> ROLE_PATTERNS = Map.of(
            "psych", Pattern.compile("(?<![а-я])(?:нейро)?психолог(?:а|у|ом|е|и|ов|ам|ами|ах)?(?![а-я])"
                    + "|психотерапевт[а-я]*|арт-терапевт[а-я]*|психоаналитик[а-я]*"),
            "logoped", Pattern.compile("(?<![а-я])логопед(?:а|у|ом|е|ы|ов|ам|ами|ах)?(?![а-я])|афазиолог[а-я]*"),
            "defect", Pattern.compile("дефектолог[а-я]*|олигофренопедагог[а-я]*|тифлопедагог[а-я]*|сурдопедагог[а-я]*"
                    + "|(?<![а-я])логопед(?:а|у|ом|е|ы|ов|ам|ами|ах)?(?![а-я])"));

    public static final Map<String, SectionRule> SECTION_RULES = Map.ofEntries(
            Map.entry("logoped",               new SectionRule(Policy.ROLE_OR_OVZ, "educational", "logoped")),
            Map.entry("defektologia",          new SectionRule(Policy.ROLE_OR_OVZ, "educational", "defect")),
            Map.entry("detskaya-psihologiya",  new SectionRule(Policy.ROLE_OR_OVZ, "psychological", "psych")),
            Map.entry("neyropsihologiya",      new SectionRule(Policy.ROLE_OR_OVZ, "psychological", "psych")),
            Map.entry("psihologi-dlya-vzroslyh", new SectionRule(Policy.ROLE_OR_OVZ, "psychological", "psych")),
            Map.entry("preschool",             new SectionRule(Policy.REQUIRE_OVZ, "educational", null)),
            Map.entry("pedagogika",            new SectionRule(Policy.REQUIRE_OVZ, "educational", null)),
            Map.entry("sport",                 new SectionRule(Policy.REQUIRE_OVZ, "commercial", null)),
            // сиделки: только с упоминанием инвалидности/ОВЗ. Хотите брать всех сиделок — замените REQUIRE_OVZ
            // на ROLE_OR_OVZ и укажите вместо null профессию (ключ "sidelka" нужно добавить в ROLE_PATTERNS).
            Map.entry("sidelka",               new SectionRule(Policy.REQUIRE_OVZ, "social", null)),
            Map.entry("jurist",                new SectionRule(Policy.SOCIAL_LEGAL, "legal", null))
    );

    public static SectionRule sectionRule(String section) {
        return section == null ? null : SECTION_RULES.get(section);
    }

    /** Дополнительные маркеры «социального» юриста (к сильным маркерам ОВЗ). */
    private static final List<Pattern> SOCIAL_LEGAL_EXTRA = compile(
            "соцвыплат\\p{L}*",
            "социальн\\p{L}*\\s+(выплат\\p{L}*|пособи\\p{L}*|защит\\p{L}*|обеспечени\\p{L}*|помощ\\p{L}*|поддержк\\p{L}*|юрист\\p{L}*)",
            "пенси\\p{L}*", "(?<![\\p{L}\\d])мсэ(?![\\p{L}\\d])", "(?<![\\p{L}\\d])ипра(?![\\p{L}\\d])",
            "опек\\p{L}*", "попечител\\p{L}*", "недееспособ\\p{L}*", "льгот\\p{L}*", "субсиди\\p{L}*",
            "детей-сирот\\p{L}*", "многодетн\\p{L}*", "малоимущ\\p{L}*", "пособи\\p{L}*",
            "средств\\p{L}*\\s+реабилитаци\\p{L}*", "технически\\p{L}*\\s+средств\\p{L}*");

    /** Слабые маркеры: сами по себе не пропускают, но добавляют баллов. */
    private static final List<String> WEAK_MARKERS = List.of(
            "коррекци", "реабилитаци", "абилитаци", "особенн", "нейрокоррекц", "сенсорн");

    // =====================================================================================
    //  СТОП-СЛОВА. Ищутся как отдельные слова (с границей слева), а не как подстрока:
    //  раньше «таро» срабатывало на «старожил», а «егэ» отсеивало даже психологов.
    //    HARD_STOP — эзотерика и красота: отсев ВСЕГДА;
    //    SOFT_STOP — «не по теме», если человек не психолог/логопед/дефектолог по профилю.
    //                Психолог, упомянувший ЕГЭ («снимаю тревожность перед экзаменами») или прошлую
    //                работу менеджером, больше не отсеивается.
    // =====================================================================================
    private static final String W = "(?<![\\p{L}\\d])";

    private static final List<Pattern> HARD_STOP = compile(
            W + "таро(?![\\p{L}\\d])", W + "астролог\\p{L}*", W + "нумеролог\\p{L}*", W + "гадани\\p{L}*",
            W + "эзотерик\\p{L}*", W + "маникюр\\p{L}*", W + "косметолог\\p{L}*", W + "массаж лица");

    private static final List<Pattern> SOFT_STOP = compile(
            W + "егэ(?![\\p{L}\\d])", W + "огэ(?![\\p{L}\\d])",
            W + "репетитор по (?:математике|английскому|русскому|литературе)",
            W + "коуч по бизнесу", W + "бизнес-тренер\\p{L}*", W + "менеджер по продажам", W + "маркетолог\\p{L}*",
            W + "ремонт(?:а|у|ом|е|ы|ов)?(?![\\p{L}\\d])", W + "грузоперевоз\\p{L}*",
            W + "эксперт по привлечению", W + "школа блогеров");

    /** Старый список (оставлен для совместимости; ProfiScraper использует свой строгий фильтр). */
    public static final List<String> TARGET_KEYWORDS = List.of(
            "овз", "инклюзи", "инвалидност", "аутизм", "дцп", "синдром дауна");

    // =====================================================================================
    //  РЕГИОН: ТОЛЬКО АСТРАХАНЬ И АСТРАХАНСКАЯ ОБЛАСТЬ
    //  Единый источник правды для ProfiScraper (адрес профиля) и ImportService (финальная проверка).
    //
    //  Три вердикта (RegionVerdict):
    //    ASTRAKHAN — в тексте есть НАЗВАНИЕ города/района/посёлка Астраханской области и нет других регионов;
    //    FOREIGN   — упомянут другой город/область/край/республика (Москва, Волгоград, «…обл.» и т.п.);
    //    UNKNOWN   — недостаточно данных (например, просто «Ленинский проспект»).
    //  Принимаем ТОЛЬКО при положительном подтверждении (ASTRAKHAN). Слова вроде «Ленинский», «Кировский»,
    //  «Советский» сами по себе регион НЕ доказывают — они есть в десятках городов (см. districtOnly).
    //  «Астраханская улица» (прилагательное) тоже не считается: учитывается только «Астрахань/Астрахани».
    // =====================================================================================
    public enum RegionVerdict { ASTRAKHAN, FOREIGN, UNKNOWN }

    /** Однозначные названия: город, область и населённые пункты/районы области, которых нет в других регионах. */
    private static final Pattern ASTRAKHAN_PLACE = Pattern.compile(W + "(?:"
            + "астрахан(?:ь|и|ью)(?![\\p{L}])"                                   // город (не «Астраханская ул.»)
            + "|астраханск\\p{L}*\\s+обл\\p{L}*"                                  // «Астраханская обл.»
            + "|обл\\p{L}*\\.?\\s*,?\\s*астраханск\\p{L}*"                        // «обл. Астраханская»
            + "|ахтубинск\\p{L}*|харабал\\p{L}*|камызяк\\p{L}*|икрянинск\\p{L}*|икряное"
            + "|енотаевк\\p{L}*|енотаевск\\p{L}*|наримановск\\p{L}*|нариманов(?![\\p{L}])"
            + "|началов\\p{L}*|мумр\\p{L}*|оранжерейн\\p{L}*|черноярск\\p{L}*|черн\\p{L}*\\s+яр(?![\\p{L}])"
            + "|зато\\s+знаменск\\p{L}*|знаменск\\p{L}*\\s*,?\\s*астрахан\\p{L}*"
            + ")");

    /** Только фраза «Астраханская область» — чтобы общий признак «область» не считать чужим регионом. */
    private static final Pattern ASTRAKHAN_OBLAST_PHRASE = Pattern.compile(W
            + "(?:астраханск\\p{L}*\\s+обл\\p{L}*\\.?|обл\\p{L}*\\.?\\s*,?\\s*астраханск\\p{L}*)");

    private static final String CITY_END = "(?:а|е|у|ы|и|ю|ом|ой|ем|ь)?(?![\\p{L}])";

    /** Крупные города и регионы за пределами области (для явного отказа). Список можно дополнять. */
    private static final Pattern FOREIGN_PLACE = Pattern.compile(W + "(?:"
            + "москв|санкт-петербург|петербург|новосибирск|екатеринбург|нижн\\p{L}*\\s+новгород|казан|челябинск"
            + "|самар|омск|ростов|уф|перм|воронеж|волгоград|саратов|краснодар|сочи|тюмен|тольятти|ижевск"
            + "|барнаул|иркутск|хабаровск|владивосток|ярославл|махачкал|грозн|ставрополь|пятигорск|томск"
            + "|кемеров|оренбург|липецк|тул|курск|рязан|пенз|ульяновск|красноярск|элист|мытищ|балаших|химк"
            + "|королев|подольск|люберц|одинцов|красногорск|домодедов|зеленоград|щелков|реутов"
            + "|алматы|астан|атырау|минск|киев|харьков|одесс"
            + ")" + CITY_END
            + "|" + W + "(?:московск|ленинградск)\\p{L}*\\s+обл\\p{L}*"
            + "|" + W + "(?:калмыки\\p{L}*|дагестан\\p{L}*|казахстан\\p{L}*)");

    /** Общие признаки другого региона: «…ская обл.», «край», «республика». */
    private static final Pattern FOREIGN_GENERIC = Pattern.compile(W
            + "(?:област\\p{L}*|обл\\.|край|края|краю|краем|республик\\p{L}*|авт\\.?\\s*округ\\p{L}*)(?![\\p{L}])");

    /**
     * Названия районов, которые есть и в Астрахани, и в других городах России («Ленинский», «Кировский»,
     * «Советский», «Приволжский», «Красноярский», «Володарский», «Лиманский», «Знаменск»…).
     * Сами по себе они доказательством региона НЕ являются.
     */
    private static final String DISTRICT_STEMS =
            "(?:ленинск|кировск|советск|трусовск|приволжск|красноярск|володарск|лиманск|лиман|знаменск"
                    + "|красн\\p{L}*\\s+яр)";

    /** Строка состоит ТОЛЬКО из названия района («Кировский», «Ленинский район», «г. Знаменск»). */
    private static final Pattern BARE_DISTRICT = Pattern.compile(
            "^(?:г\\.?\\s*|п\\.?\\s*|пос\\.?\\s*)?" + DISTRICT_STEMS + "\\p{L}*"
                    + "(?:\\s+(?:район\\p{L}*|р-н\\.?|р-он\\.?|округ\\p{L}*))?$");

    private static final Pattern CITY_DISTRICT = Pattern.compile(
            "^(?:ленинск|кировск|советск|трусовск)\\p{L}*(?:\\s+(?:район\\p{L}*|р-н\\.?|р-он\\.?))?$");

    public static final List<String> REMOTE_MARKERS = List.of(
            "дистанцион", "онлайн", "online", "удаленно", "удалённо");


    // ---------- вспомогательные функции ----------

    private static List<Pattern> compile(String... regexes) {
        List<Pattern> list = new ArrayList<>();
        for (String r : regexes) list.add(Pattern.compile(r));
        return List.copyOf(list);
    }

    public static String norm(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replace('ё', 'е');
    }

    // ---------- регион ----------

    /** Вердикт по тексту адреса/региона (см. описание RegionVerdict). Любой «чужой» регион в тексте => FOREIGN. */
    public static RegionVerdict classifyRegion(String text) {
        String n = norm(text);
        if (n.isBlank()) return RegionVerdict.UNKNOWN;
        String withoutOblast = ASTRAKHAN_OBLAST_PHRASE.matcher(n).replaceAll(" ");
        if (FOREIGN_PLACE.matcher(withoutOblast).find() || FOREIGN_GENERIC.matcher(withoutOblast).find()) {
            return RegionVerdict.FOREIGN;
        }
        return ASTRAKHAN_PLACE.matcher(n).find() ? RegionVerdict.ASTRAKHAN : RegionVerdict.UNKNOWN;
    }

    /** В тексте названо конкретное место ЗА пределами области (Москва, Волгоград…). Общие слова вроде «край» не считаются. */
    public static boolean hasForeignPlace(String text) {
        String n = ASTRAKHAN_OBLAST_PHRASE.matcher(norm(text)).replaceAll(" ");
        return FOREIGN_PLACE.matcher(n).find();
    }

    /** В тексте названа Астрахань, город или район Астраханской области (однозначные названия). */
    public static boolean mentionsAstrakhan(String text) {
        return ASTRAKHAN_PLACE.matcher(norm(text)).find();
    }

    /** Адрес подтверждён как астраханский: есть название места области и нет чужих мест. */
    public static boolean isAstrakhanAddress(String text) {
        return mentionsAstrakhan(text) && !hasForeignPlace(text);
    }

    // ---------- «была в сети» ----------

    /** «Была в сети больше года назад», «Был в сети 2 года назад», «Была в сети год назад». */
    private static final Pattern LONG_OFFLINE = Pattern.compile(
            "(?<![\\p{L}])(?:был|была|были)\\s+в\\s+сети\\s+"
                    + "(?:(?:больше|более)\\s+(?:одного\\s+)?года|(?:\\d+\\s+)?(?:год|года|лет)\\s+назад)");

    /** Специалист давно не появлялся на сайте: такого кандидата считаем неактивным. */
    public static boolean isLongInactive(String text) {
        return LONG_OFFLINE.matcher(norm(text)).find();
    }

    /** true — адрес подтверждён как астраханский (иначе карточка не берётся). */
    public static boolean isAstrakhanRegion(String text) {
        return classifyRegion(text) == RegionVerdict.ASTRAKHAN;
    }

    /** Строка состоит только из названия района («Кировский», «Ленинский район»)? Это слабый, неподтверждённый признак. */
    public static boolean districtOnly(String line) {
        return BARE_DISTRICT.matcher(norm(line).trim()).matches();
    }

    /** Район именно города Астрахани (Ленинский, Кировский, Советский, Трусовский). */
    public static boolean isCityDistrict(String line) {
        return CITY_DISTRICT.matcher(norm(line).trim()).matches();
    }

    public static boolean looksRemoteOnly(String text) {
        String t = norm(text);
        return REMOTE_MARKERS.stream().anyMatch(t::contains) && !isAstrakhanRegion(t);
    }

    // ---------- стоп-слова ----------

    private static boolean matchesAny(List<Pattern> patterns, String normalized) {
        for (Pattern p : patterns) if (p.matcher(normalized).find()) return true;
        return false;
    }

    /** Эзотерика/красота — отсев всегда. */
    public static boolean hasHardStopWord(String text) {
        return matchesAny(HARD_STOP, norm(text));
    }

    /** «Не по теме» — отсев, если человек не психолог/логопед/дефектолог по профилю. */
    public static boolean hasSoftStopWord(String text) {
        return matchesAny(SOFT_STOP, norm(text));
    }

    // ---------- «самоописание» для определения профессии ----------

    /**
     * Самоописание специалиста: строка «Квалификация: …» + начало «О себе» (первые 350 символов) — без рейтинга,
     * аудитории и прочего служебного текста Профи, которые раньше занимали окно в 300 символов.
     * Для остальных случаев — название + первые 300 символов.
     */
    public static String buildHeadline(String source, String title, String text) {
        String t = text == null ? "" : text;
        if ("PROFI".equals(source)) {
            StringBuilder sb = new StringBuilder();
            for (String line : t.split("\\R")) {
                if (line.startsWith("Квалификация:")) sb.append(line).append(' ');
                else if (line.startsWith("О себе:")) {
                    String about = line.substring("О себе:".length()).trim();
                    sb.append(about.length() > 350 ? about.substring(0, 350) : about);
                }
            }
            if (sb.length() > 0) return sb.toString().trim();
            return t.length() > 300 ? t.substring(0, 300) : t;
        }
        String head = t.length() > 300 ? t.substring(0, 300) : t;
        return ((title == null ? "" : title) + " " + head).trim();
    }

    /** Сколько РАЗНЫХ сильных маркеров встретилось (ОВЗ, инклюзия, РАС, ДЦП …). */
    public static int countStrongMarkers(String text) {
        String t = norm(text);
        int n = 0;
        for (Pattern p : STRONG_MARKERS) if (p.matcher(t).find()) n++;
        return n;
    }

    private static int countSocialLegal(String text) {
        String t = norm(text);
        int n = 0;
        for (Pattern p : SOCIAL_LEGAL_EXTRA) if (p.matcher(t).find()) n++;
        return n;
    }

    private static int countWeakMarkers(String text) {
        String t = norm(text);
        int n = 0;
        for (String w : WEAK_MARKERS) if (t.contains(w)) n++;
        return n;
    }

    private static Group detectGroup(String text) {
        String t = norm(text);
        if (t.isBlank()) return null;
        for (Group g : GROUPS) {
            for (String s : g.specialties()) if (t.contains(norm(s))) return g;
        }
        return null;
    }

    /**
     * Приводит категорию карточки к коду из GROUPS. Нужна для старых карточек, у которых категория сохранена
     * по-другому (по-русски, с другим регистром, пустая): раньше из-за этого у них пропадал вид услуги.
     * Порядок: само значение → раздел Профи (SECTION_RULES) → определение по тексту. Не нашли — null.
     */
    public static String normalizeCategory(String stored, String section, String title, String text) {
        String n = stored == null ? "" : norm(stored).trim();
        if (!n.isEmpty()) {
            for (Group g : GROUPS) if (n.equals(g.code()) || n.equals(norm(g.title()))) return g.code();
            if (n.contains("психолог") || n.contains("psych")) return "psychological";
            if (n.contains("образоват") || n.contains("educ") || n.contains("педагог")) return "educational";
            if (n.contains("медиц") || n.contains("medic") || n.contains("здоров")) return "medical";
            if (n.contains("юрид") || n.contains("legal") || n.contains("law")) return "legal";
            if (n.contains("социал") || n.contains("social")) return "social";
            if (n.contains("коммерч") || n.contains("commerc") || n.contains("business")) return "commercial";
        }
        SectionRule sr = sectionRule(section);
        if (sr != null && sr.category() != null) return sr.category();
        String blob = (title == null ? "" : title) + " " + (text == null ? "" : text);
        Pattern psych = ROLE_PATTERNS.get("psych");
        if (psych != null && psych.matcher(norm(blob)).find()) return "psychological";
        return detectCategory(blob);
    }

    /** Категория по найденной специальности (первая подошедшая) или null. */
    public static String detectCategory(String text) {
        Group g = detectGroup(text);
        return g == null ? null : g.code();
    }

    /**
     * ГЛАВНАЯ ОЦЕНКА ПО ПРАВИЛАМ.
     *
     * @param headline самоописание специалиста (квалификация, начало «О себе») или название вакансии
     * @param fullText весь текст резюме/объявления
     * @param section  раздел-источник (см. SECTION_RULES) или null
     *
     * Логика:
     *  1. стоп-слова: эзотерика/красота => 0 всегда; «не по теме» (ЕГЭ, продажи…) => 0, только если
     *     профессия (психолог/логопед/дефектолог) по профилю не подтверждена;
     *  2. у раздела есть правило (SECTION_RULES) => применяем его:
     *       ROLE_OR_OVZ  — профессия подтверждена профилем => autoPass, балл ≥ 70; иначе нужен маркер ОВЗ;
     *       REQUIRE_OVZ  — нужен сильный маркер ОВЗ/инклюзии/РАС/ДЦП…;
     *       SOCIAL_LEGAL — нужен маркер ОВЗ ИЛИ социально-правовой маркер;
     *  3. общий случай (раздела нет в списке): психолог в самоописании => autoPass, остальные — только с маркером;
     *  4. «СЕРАЯ ЗОНА»: сильного маркера нет, но ≥2 слабых (коррекция, особенные, сенсорная…) —
     *     балл 40: без ИИ такая карточка не показывается, с ИИ решает ИИ.
     */
    public static RuleResult evaluate(String headline, String fullText, String section) {
        String hl = headline == null ? "" : headline;
        String ft = fullText == null ? "" : fullText;
        String all = hl + " " + ft;

        SectionRule sr = sectionRule(section);
        Policy policy = sr == null ? Policy.DEFAULT : sr.policy();

        // ПРОФЕССИЯ определяется по самоописанию (квалификация + начало «О себе») и названиям услуг —
        // а НЕ по разделу сайта, в который специалист попал (Профи показывает педагогов в «психологии»).
        String evidence = norm(hl + " " + servicesPart(ft));
        Pattern role = sr == null ? ROLE_PATTERNS.get("psych")
                : (sr.roleKey() == null ? null : ROLE_PATTERNS.get(sr.roleKey()));
        boolean roleOk = role != null && role.matcher(evidence).find();

        // Стоп-слова: эзотерика/красота — всегда; «не по теме» (ЕГЭ, продажи…) — только если профессия не подтверждена.
        if (hasHardStopWord(all)) return new RuleResult(null, 0, 0, false, "стоп-слово");
        if (!roleOk && hasSoftStopWord(all)) return new RuleResult(null, 0, 0, false, "стоп-слово");

        int strong = countStrongMarkers(all);
        int weak = countWeakMarkers(all);

        if (roleOk) {   // психолог / логопед / дефектолог по самому профилю — берём без маркеров
            String cat = sr == null ? "psychological" : sr.category();
            return new RuleResult(cat, Math.min(100, 70 + Math.min(30, strong * 10 + weak * 3)), strong, true, null);
        }

        // Все остальные (в т.ч. педагоги): нужны упоминания ОВЗ и т.п. ГДЕ УГОДНО в профиле
        // (описание, образование, опыт, достижения — весь текст передаётся сюда целиком)
        boolean legal = policy == Policy.SOCIAL_LEGAL;
        int hits = legal ? strong + countSocialLegal(all) : strong;
        return requireMarkers(nonPsychCategory(hl, ft, sr), hits, strong, weak, legal);
    }

    /** Категория для не-психолога: сначала по тексту (без психологов), иначе по разделу. */
    private static String nonPsychCategory(String headline, String fullText, SectionRule sr) {
        for (String text : new String[]{headline, fullText}) {
            String t = norm(text);
            if (t.isBlank()) continue;
            for (Group g : GROUPS) {
                if ("psychological".equals(g.code())) continue;
                for (String sp : g.specialties()) if (t.contains(norm(sp))) return g.code();
            }
        }
        if (sr == null) return null;
        return "psychological".equals(sr.category()) ? "educational" : sr.category();
    }

    /** Часть текста после «Услуги:» (названия услуг специалиста). */
    private static String servicesPart(String text) {
        int i = text.lastIndexOf("Услуги:");
        return i < 0 ? "" : text.substring(i + 7);
    }

    private static RuleResult requireMarkers(String category, int hits, int strong, int weak, boolean legal) {
        if (hits == 0) {
            String why = legal ? "нет маркеров социального юриста (инвалидность, МСЭ, пособия…)"
                    : "нет упоминания ОВЗ / инклюзии / РАС / ДЦП / реабилитационных центров";
            return weak >= 2 ? new RuleResult(category, 40, 0, false, RuleResult.GRAY_REASON)
                    : new RuleResult(category, 0, 0, false, why);
        }
        int score = category == null ? 45 + Math.min(30, (hits - 1) * 10)
                : 60 + Math.min(40, (hits - 1) * 10 + weak * 3);
        return new RuleResult(category, Math.min(100, score), strong, false, null);
    }

    public static RuleResult evaluate(String headline, String fullText) {
        return evaluate(headline, fullText, null);
    }

    /** Совместимость со старым кодом. */
    public static int ruleScore(String text) {
        return evaluate("", text).score();
    }

    /** Текст критериев для промпта ИИ. */
    public static String promptDescription() {
        StringBuilder sb = new StringBuilder();
        for (Group g : GROUPS) {
            sb.append("- ").append(g.code()).append(" (").append(g.title()).append("): ")
                    .append(String.join(", ", g.specialties())).append('\n');
        }
        return sb.toString();
    }
}
