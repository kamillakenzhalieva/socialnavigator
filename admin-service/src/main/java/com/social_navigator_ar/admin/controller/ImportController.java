package com.social_navigator_ar.admin.controller;

import com.social_navigator_ar.admin.model.ImportHidden;
import com.social_navigator_ar.admin.model.ImportRun;
import com.social_navigator_ar.admin.model.ImportedVacancy;
import com.social_navigator_ar.admin.model.ImportedVacancy.Status;
import com.social_navigator_ar.admin.model.Login;
import com.social_navigator_ar.admin.parser.ImportService;
import com.social_navigator_ar.admin.parser.ParserCriteria;
import com.social_navigator_ar.admin.parser.ParserProperties;
import com.social_navigator_ar.admin.repository.ImportHiddenRepository;
import com.social_navigator_ar.admin.repository.ImportRunRepository;
import com.social_navigator_ar.admin.repository.ImportedVacancyRepository;
import com.social_navigator_ar.admin.repository.LoginRepository;
import com.social_navigator_ar.admin.service.AdminNotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Страница «Импорт данных» — рабочий кабинет администратора.
 *
 * Вкладки и кто что видит:
 *   «Все кандидаты»      — всё, что нашёл парсер. Обычный админ видит тех, кого ещё никто не взял;
 *                          супер-админ видит всех, у «занятых» подписано, кто и когда связался.
 *   «Мои кандидаты»      — те, кому админ нажал «Написал(а)». У других обычных админов они пропадают.
 *   «Ожидают добавления» — после «Ответ получен». ВИДНЫ ВСЕМ администраторам с пометкой, какой админ связался.
 *                          В реестр через импорт НЕ добавляем: человек сам заполняет форму на сайте.
 *
 * Скрытие: обычный админ скрывает только «своих» и «ожидающих» — и только у себя. Супер-админ скрывает
 * кандидата для всех (статус DISMISSED).
 *
 * Ошибки парсера (сеть, таймауты) на страницу НЕ выводятся: они пишутся только в журнал сервера.
 */
@Controller
@RequestMapping("/admin/import")
@PreAuthorize("hasRole('ADMIN')")
public class ImportController {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final List<Status> HIDDEN = List.of(Status.AUTO_REJECTED, Status.DISMISSED);
    private static final List<Status> CLAIMABLE = List.of(Status.NEW, Status.VIEWED, Status.CONTACTED);

    private final ImportService importService;
    private final ImportedVacancyRepository vacancies;
    private final ImportRunRepository runs;
    private final ImportHiddenRepository hidden;
    private final LoginRepository loginRepository;
    private final ParserProperties props;
    private final AdminNotificationService notifications;

    public ImportController(ImportService importService, ImportedVacancyRepository vacancies,
                            ImportRunRepository runs, ImportHiddenRepository hidden,
                            LoginRepository loginRepository, ParserProperties props,
                            AdminNotificationService notifications) {
        this.notifications = notifications;
        this.importService = importService;
        this.vacancies = vacancies;
        this.runs = runs;
        this.hidden = hidden;
        this.loginRepository = loginRepository;
        this.props = props;
    }

    @GetMapping
    public String page(Model model, Authentication authentication) {
        Login admin = loginRepository.findByEmail(authentication.getName()).orElse(null);
        boolean isSuper = admin != null && admin.isSuperAdmin();
        Long myId = admin == null ? null : admin.getId();
        model.addAttribute("adminUser", admin);
        model.addAttribute("isSuperAdmin", isSuper);

        ImportRun lastRun = runs.findFirstByOrderByStartedAtDesc().orElse(null);
        LocalDateTime lastRunStart = lastRun == null ? null : lastRun.getStartedAt();

        Set<Long> hiddenForMe = new HashSet<>();
        if (myId != null) hidden.findByAdminId(myId).forEach(h -> hiddenForMe.add(h.getVacancyId()));

        List<ImportedVacancy> visible = new ArrayList<>();
        Map<Long, String> cardTabs = new HashMap<>();
        Map<Long, String> catOf = new HashMap<>();
        Set<Long> mineIds = new HashSet<>();
        Set<Long> newIds = new HashSet<>();
        int cAll = 0, cMine = 0, cAwait = 0;

        for (ImportedVacancy v : vacancies.findByStatusNotInOrderByFoundAtDesc(HIDDEN)) {
            if (!isSuper && hiddenForMe.contains(v.getId())) continue;   // обычный админ скрыл у себя

            Long owner = v.getContactedById();
            boolean claimed = owner != null;
            boolean isMine = claimed && owner.equals(myId);
            boolean awaiting = v.getStatus() == Status.AWAITING;
            // чужой «в работе» кандидат пропадает у обычных админов; «ожидающие» видны всем
            if (!isSuper && claimed && !isMine && !awaiting) continue;

            StringBuilder tabs = new StringBuilder();
            if (isSuper || !claimed) { tabs.append("all "); cAll++; }
            if (isMine && v.getStatus() == Status.CONTACTED) { tabs.append("mine "); cMine++; }
            if (awaiting) { tabs.append("awaiting "); cAwait++; }
            if (tabs.length() == 0) continue;

            // «Новый» — только добавленные с последнего запуска парсера и ещё никем не взятые
            if (!claimed && lastRunStart != null && !v.getFoundAt().isBefore(lastRunStart)
                    && (v.getStatus() == Status.NEW || v.getStatus() == Status.VIEWED)) {
                newIds.add(v.getId());
            }
            if (isMine) mineIds.add(v.getId());
            cardTabs.put(v.getId(), tabs.toString().trim());
            // вид услуги: приводим к коду (у старых карточек категория могла быть сохранена иначе)
            String cat = ParserCriteria.normalizeCategory(v.getCategory(), v.getSection(), v.getTitle(), v.getSnippet());
            if (cat != null) catOf.put(v.getId(), cat);
            visible.add(v);
        }
        // Новые — выше; внутри группы порядок «свежие сверху» уже задан запросом
        visible.sort(Comparator.comparing((ImportedVacancy v) -> !newIds.contains(v.getId())));

        model.addAttribute("vacancies", visible);
        model.addAttribute("cardTabs", cardTabs);
        model.addAttribute("catOf", catOf);
        model.addAttribute("mineIds", mineIds);
        model.addAttribute("newIds", newIds);
        model.addAttribute("tabCounts", Map.of("all", cAll, "mine", cMine, "awaiting", cAwait));
        model.addAttribute("newCount", newIds.size());

        Map<String, String> categoryTitles = new LinkedHashMap<>();
        ParserCriteria.GROUPS.forEach(g -> categoryTitles.put(g.code(), g.title()));
        model.addAttribute("categoryTitles", categoryTitles);
        model.addAttribute("catalogs", importService.catalogs());

        model.addAttribute("lastRun", lastRun);
        model.addAttribute("running", importService.isRunning());
        model.addAttribute("demoMode", props.isDemoMode());
        model.addAttribute("aiConfigured", props.getYandex().isConfigured());
        return "admin-import";
    }

    /**
     * Ручной запуск парсера по ОДНОМУ каталогу (чтобы не работал слишком долго).
     * Тело: {"catalog": "<ключ каталога>"}. Ночной запуск по расписанию обходит все каталоги.
     */
    @PostMapping("/run")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> run(@RequestBody(required = false) Map<String, String> body) {
        String catalog = body == null ? null : body.get("catalog");
        if (catalog == null || catalog.isBlank() || !importService.isKnownCatalog(catalog)) {
            return ResponseEntity.badRequest().body(Map.of("started", false, "message", "Выберите каталог для запуска"));
        }
        boolean started = importService.startAsync("MANUAL", catalog);
        return ResponseEntity.ok(Map.of("started", started,
                "message", started ? "Парсер запущен" : "Парсер уже работает"));
    }

    /** Живая статистика и итог последнего запуска. Текстов ошибок здесь нет намеренно. */
    @GetMapping("/status")
    @ResponseBody
    public Map<String, Object> status() {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("running", importService.isRunning());
        res.put("progress", importService.getProgress().snapshot());
        ImportRun r = runs.findFirstByOrderByStartedAtDesc().orElse(null);
        if (r != null) {
            Map<String, Object> last = new LinkedHashMap<>();
            last.put("startedAt", r.getStartedAt().format(FMT));
            last.put("added", r.getAdded());
            last.put("rejected", r.getRejected());
            last.put("duration", duration(r));
            res.put("lastRun", last);
        }
        return res;
    }

    /** «Просмотрено»: открыт исходник карточки. Меняет только статус NEW. */
    @PostMapping("/{id}/viewed")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> viewed(@PathVariable Long id) {
        return vacancies.findById(id).map(v -> {
            if (v.getStatus() == Status.NEW) { v.setStatus(Status.VIEWED); vacancies.save(v); }
            return ResponseEntity.ok(Map.<String, Object>of("status", v.getStatus().name()));
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** «Написал(а)»: кандидат переходит в «Мои кандидаты» этого администратора и пропадает у остальных обычных админов. */
    @PostMapping("/{id}/contact")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> contact(@PathVariable Long id, Authentication authentication) {
        Login admin = loginRepository.findByEmail(authentication.getName()).orElse(null);
        if (admin == null) return ResponseEntity.status(403).body(Map.of("message", "Нет доступа"));
        int changed = vacancies.claim(id, admin.getId(), admin.getName(), LocalDateTime.now(),
                Status.CONTACTED, CLAIMABLE);
        if (changed == 1) {
            notifications.record("IMPORT_CONTACTED", "Админ " + admin.getName() + " связался с кандидатом из импорта (№" + id + ")");
            return ResponseEntity.ok(Map.of("status", Status.CONTACTED.name()));
        }
        return vacancies.findById(id).map(v -> Objects.equals(v.getContactedById(), admin.getId())
                        ? ResponseEntity.ok(Map.<String, Object>of("status", v.getStatus().name()))
                        : ResponseEntity.status(409).body(Map.<String, Object>of("message", "Этого кандидата уже взял другой администратор")))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** «Ответ получен»: кандидат уходит в «Ожидают добавления в реестр» (форму он заполняет на сайте сам). */
    @PostMapping("/{id}/answered")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> answered(@PathVariable Long id, Authentication authentication) {
        return ownerAction(id, authentication, Status.CONTACTED, Status.AWAITING, true);
    }

    /** «Связаться снова»: из «Ожидают добавления» кандидат возвращается в «Мои кандидаты». */
    @PostMapping("/{id}/reopen")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> reopen(@PathVariable Long id, Authentication authentication) {
        return ownerAction(id, authentication, Status.AWAITING, Status.CONTACTED, false);
    }

    /**
     * «Скрыть». Супер-админ — для всех (DISMISSED). Обычный админ — только у себя и только своих («Мои») и
     * «Ожидают добавления»; в «Все кандидаты» скрывать ему нельзя.
     */
    @PostMapping("/{id}/hide")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> hide(@PathVariable Long id, Authentication authentication) {
        Login admin = loginRepository.findByEmail(authentication.getName()).orElse(null);
        if (admin == null) return ResponseEntity.status(403).body(Map.of("message", "Нет доступа"));
        return vacancies.findById(id).map(v -> {
            if (admin.isSuperAdmin()) {
                v.setStatus(Status.DISMISSED);
                vacancies.save(v);
                return ResponseEntity.ok(Map.<String, Object>of("hidden", "all"));
            }
            boolean ownContacted = v.getStatus() == Status.CONTACTED && Objects.equals(v.getContactedById(), admin.getId());
            if (!(ownContacted || v.getStatus() == Status.AWAITING)) {
                return ResponseEntity.status(409).body(Map.<String, Object>of("message", "Действие недоступно"));
            }
            if (!hidden.existsByVacancyIdAndAdminId(v.getId(), admin.getId())) {
                hidden.save(new ImportHidden(v.getId(), admin.getId()));
            }
            return ResponseEntity.ok(Map.<String, Object>of("hidden", "me"));
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    private ResponseEntity<Map<String, Object>> ownerAction(Long id, Authentication authentication,
                                                            Status from, Status to, boolean markAnswered) {
        Login admin = loginRepository.findByEmail(authentication.getName()).orElse(null);
        if (admin == null) return ResponseEntity.status(403).body(Map.of("message", "Нет доступа"));
        return vacancies.findById(id).map(v -> {
            if (!Objects.equals(v.getContactedById(), admin.getId()) || v.getStatus() != from) {
                return ResponseEntity.status(409).body(Map.<String, Object>of("message", "Действие недоступно"));
            }
            v.setStatus(to);
            v.setAnsweredAt(markAnswered ? LocalDateTime.now() : null);
            vacancies.save(v);
            if (markAnswered) {
                notifications.record("IMPORT_ANSWERED", "Кандидат «" + (v.getPersonName() == null ? "№" + v.getId() : v.getPersonName())
                        + "» ответил админу " + admin.getName() + " — ожидает добавления в реестр");
            }
            return ResponseEntity.ok(Map.<String, Object>of("status", to.name()));
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** Длительность запуска в виде «5 мин 12 с» (для незавершённого — пустая строка). */
    private static String duration(ImportRun r) {
        if (r.getStartedAt() == null || r.getFinishedAt() == null) return "";
        long sec = Math.max(0, Duration.between(r.getStartedAt(), r.getFinishedAt()).getSeconds());
        long h = sec / 3600, m = (sec % 3600) / 60, s = sec % 60;
        if (h > 0) return h + " ч " + m + " мин";
        if (m > 0) return m + " мин " + s + " с";
        return s + " с";
    }
}
