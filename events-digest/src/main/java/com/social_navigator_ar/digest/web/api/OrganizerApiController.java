package com.social_navigator_ar.digest.web.api;

import com.social_navigator_ar.digest.domain.Event;
import com.social_navigator_ar.digest.integration.CurrentUserProvider;
import com.social_navigator_ar.digest.integration.DigestUser;
import com.social_navigator_ar.digest.service.OrganizerService;
import com.social_navigator_ar.digest.web.dto.EventStatsDto;
import com.social_navigator_ar.digest.web.dto.OrganizerEventDto;
import com.social_navigator_ar.digest.web.dto.OrganizerEventForm;
import com.social_navigator_ar.digest.web.dto.TicketDto;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Кабинет организатора: ведение мероприятий, статистика продаж и комиссии, отметка прихода.
 */
@RestController
@RequestMapping("/api/digest/organizer")
public class OrganizerApiController {

    private final OrganizerService organizerService;
    private final CurrentUserProvider currentUserProvider;

    public OrganizerApiController(OrganizerService organizerService,
                                  CurrentUserProvider currentUserProvider) {
        this.organizerService = organizerService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping("/events")
    public List<OrganizerEventDto> myEvents() {
        return organizerService.myEvents(currentUserProvider.require());
    }

    @PostMapping("/events")
    public OrganizerEventDto create(@Valid @RequestBody OrganizerEventForm form) {
        DigestUser user = currentUserProvider.require();
        Event event = organizerService.createEvent(user, form);
        return organizerService.toDto(user, event.getId());
    }

    @PutMapping("/events/{id}")
    public OrganizerEventDto update(@PathVariable Long id, @Valid @RequestBody OrganizerEventForm form) {
        DigestUser user = currentUserProvider.require();
        organizerService.updateEvent(user, id, form);
        return organizerService.toDto(user, id);
    }

    @PostMapping("/events/{id}/ticket-types")
    public OrganizerEventDto addTicketType(@PathVariable Long id, @Valid @RequestBody OrganizerEventForm form) {
        DigestUser user = currentUserProvider.require();
        organizerService.addTicketType(user, id, form);
        return organizerService.toDto(user, id);
    }

    @PostMapping("/events/{id}/publish")
    public OrganizerEventDto publish(@PathVariable Long id) {
        DigestUser user = currentUserProvider.require();
        organizerService.publishEvent(user, id);
        return organizerService.toDto(user, id);
    }

    @PostMapping("/events/{id}/cancel")
    public OrganizerEventDto cancel(@PathVariable Long id) {
        DigestUser user = currentUserProvider.require();
        organizerService.cancelEvent(user, id);
        return organizerService.toDto(user, id);
    }

    @GetMapping("/events/{id}")
    public OrganizerEventDto detail(@PathVariable Long id) {
        return organizerService.toDto(currentUserProvider.require(), id);
    }

    @GetMapping("/events/{id}/stats")
    public EventStatsDto stats(@PathVariable Long id) {
        return organizerService.stats(currentUserProvider.require(), id);
    }

    @GetMapping("/events/{id}/participants")
    public List<TicketDto> participants(@PathVariable Long id) {
        return organizerService.participants(currentUserProvider.require(), id);
    }

    @PostMapping("/tickets/{code}/check-in")
    public TicketDto checkIn(@PathVariable String code) {
        return organizerService.checkIn(currentUserProvider.require(), code);
    }
}
