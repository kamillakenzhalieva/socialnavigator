package com.social_navigator_ar.admin.controller;

import com.social_navigator_ar.admin.model.Login;
import com.social_navigator_ar.admin.provider.SpecialistRow;
import com.social_navigator_ar.admin.repository.LoginRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;
import java.util.TreeSet;

/**
 * «Реестр специалистов» — специалисты, чьи анкеты прошли модерацию (provider_profiles: type = SPECIALIST,
 * verification_status = VERIFIED). Раньше здесь были тестовые данные SpecialistApplication.
 */
@Controller
@RequestMapping("/admin/specialists")
@PreAuthorize("hasRole('ADMIN')")
public class AdminSpecialistsController {

    private static final String SQL = """
            SELECT p.id, p.full_name, p.display_name, p.specialization, p.profession, p.experience_years,
                   p.contact_phone, p.contact_email, p.website, p.description, p.verified_at,
<<<<<<< Updated upstream
                   m.image_url,
=======
                   m.id AS marker_id, m.image_url, COALESCE(m.expert_verified, false) AS expert_verified,
>>>>>>> Stashed changes
                   (SELECT d.id FROM public.provider_documents d WHERE d.profile_id = p.id
                     ORDER BY (d.doc_type = 'DIPLOMA') DESC, d.uploaded_at DESC LIMIT 1) AS doc_id
            FROM public.provider_profiles p
            LEFT JOIN public.markers m ON m.id = p.marker_id
            WHERE p.type = 'SPECIALIST' AND p.verification_status = 'VERIFIED'
            ORDER BY p.verified_at DESC NULLS LAST, p.id DESC
            """;

    private final JdbcTemplate jdbc;
    private final LoginRepository loginRepository;

    public AdminSpecialistsController(JdbcTemplate jdbc, LoginRepository loginRepository) {
        this.jdbc = jdbc;
        this.loginRepository = loginRepository;
    }

    @GetMapping
    public String registry(Model model, Authentication authentication) {
        Login admin = loginRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("Администратор не найден"));
        model.addAttribute("adminUser", admin);
        model.addAttribute("isSuperAdmin", admin.isSuperAdmin());

        List<SpecialistRow> list = jdbc.query(SQL, (rs, i) -> {
            String full = rs.getString("full_name");
            String name = full != null && !full.isBlank() ? full : rs.getString("display_name");
<<<<<<< Updated upstream
            Object docId = rs.getObject("doc_id");
            Object years = rs.getObject("experience_years");
            return new SpecialistRow(
                    rs.getLong("id"), name, rs.getString("specialization"), rs.getString("profession"),
                    years == null ? null : years + " лет",
                    rs.getString("contact_phone"), rs.getString("contact_email"), rs.getString("website"),
                    rs.getString("description"), rs.getString("image_url"),
                    docId == null ? null : "/api/admin/verifications/documents/" + docId + "/file",
                    rs.getTimestamp("verified_at") == null ? null : rs.getTimestamp("verified_at").toLocalDateTime());
=======
            Long docId = rs.getObject("doc_id") != null ? rs.getLong("doc_id") : null;
            String diploma = docId != null ? "/api/admin/verifications/documents/" + docId + "/file" : null;
            Long markerId = rs.getObject("marker_id") != null ? rs.getLong("marker_id") : null;
            boolean expert = rs.getBoolean("expert_verified");
            Integer years = rs.getObject("experience_years") != null ? rs.getInt("experience_years") : null;
            String exp = years != null ? years + " лет" : null;
            return new SpecialistRow(
                    rs.getLong("id"),
                    markerId,
                    name,
                    rs.getString("specialization"),
                    rs.getString("profession"),
                    exp,
                    rs.getString("contact_phone"),
                    rs.getString("contact_email"),
                    rs.getString("website"),
                    rs.getString("description"),
                    rs.getString("image_url"),
                    diploma,
                    rs.getTimestamp("verified_at") != null ? rs.getTimestamp("verified_at").toLocalDateTime() : null,
                    expert
            );
>>>>>>> Stashed changes
        });
        model.addAttribute("specialists", list);

        TreeSet<String> specializations = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        TreeSet<String> professions = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (SpecialistRow s : list) {
            if (s.getSpecialization() != null && !s.getSpecialization().isBlank()) specializations.add(s.getSpecialization().trim());
            if (s.getProfession() != null && !s.getProfession().isBlank()) professions.add(s.getProfession().trim());
        }
        model.addAttribute("specializations", specializations);
        model.addAttribute("formats", professions); // имя атрибута сохранено: второй фильтр теперь по профессии
        return "admin-specialists";
    }
}
