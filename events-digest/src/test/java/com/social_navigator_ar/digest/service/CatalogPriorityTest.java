package com.social_navigator_ar.digest.service;

import com.social_navigator_ar.digest.domain.Event;
import com.social_navigator_ar.digest.domain.enums.EventCategory;
import com.social_navigator_ar.digest.domain.enums.EventStatus;
import com.social_navigator_ar.digest.integration.PriorityDirectory;
import com.social_navigator_ar.digest.repository.EventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.assertThat;

class CatalogPriorityTest {
    @Test void priorityIsAppliedBeforePaginationAndMissingProfileIsOrdinary() {
        EventRepository repo = mock(EventRepository.class);
        PriorityDirectory priorities = mock(PriorityDirectory.class);
        Event ordinary = event(1L, null, 1);
        Event promoted = event(2L, 42L, 2);
        when(repo.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(ordinary, promoted));
        when(priorities.active()).thenReturn(new PriorityDirectory.ActivePriority(Set.of(42L), Set.of(), Set.of()));
        CatalogService service = new CatalogService(repo, priorities);
        var first = service.search(null, null, null, false, null, 0, 1);
        assertThat(first.items().get(0).id()).isEqualTo(2L);
        assertThat(first.items().get(0).priorityActive()).isTrue();
        var second = service.search(null, null, null, false, null, 1, 1);
        assertThat(second.items().get(0).id()).isEqualTo(1L);
        assertThat(second.items().get(0).priorityActive()).isFalse();
    }
    private Event event(long id, Long provider, int day) {
        Event e = new Event(); e.setId(id); e.setProviderProfileId(provider);
        e.setCategory(EventCategory.CULTURE); e.setStatus(EventStatus.PUBLISHED);
        e.setStartsAt(LocalDateTime.of(2027, 1, day, 12, 0)); return e;
    }
}
