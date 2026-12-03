package com.social_navigator_ar.landings.landing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.social_navigator_ar.landings.auth.ProviderIdentity;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DraftServiceTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final OwnerAccessService access = new OwnerAccessService(jdbc);
    private final DraftDocumentValidator validator = mock(DraftDocumentValidator.class);
    private final DraftService service = new DraftService(jdbc, mapper, access, validator);
    private final ProviderIdentity pendingOwner = new ProviderIdentity(12L, "owner@example.org", "Owner",
            "SPECIALIST", 11L, "SPECIALIST", "PENDING", "Специалист", null, null, null);

    @Test
    void pendingOwnerCanSaveOwnDraftWithExpectedVersion() throws Exception {
        JsonNode document = mapper.readTree("{" +
                "\"schemaVersion\":1,\"theme\":\"blue\",\"blocks\":[]}");
        when(validator.validateAndSerialize(document, 11L)).thenReturn(document.toString());
        when(jdbc.update(contains("UPDATE landings.landing_draft"), any(), eq(12L), eq(11L), eq(3L)))
                .thenReturn(1);
        DraftView saved = new DraftView(UUID.randomUUID(), null, false, 4L, document, null);
        when(jdbc.query(contains("JOIN landings.landing_draft"), any(RowMapper.class), eq(11L)))
                .thenReturn(List.of(saved));

        DraftView result = service.save(pendingOwner, new SaveDraftRequest(3L, document));

        assertEquals(4L, result.version());
        verify(jdbc).update(contains("UPDATE landings.landing_draft"),
                eq(document.toString()), eq(12L), eq(11L), eq(3L));
    }

    @Test
    void staleVersionReturnsConflict() throws Exception {
        JsonNode document = mapper.readTree("{" +
                "\"schemaVersion\":1,\"theme\":\"blue\",\"blocks\":[]}");
        when(validator.validateAndSerialize(document, 11L)).thenReturn(document.toString());
        when(jdbc.query(contains("JOIN landings.landing_draft"), any(RowMapper.class), eq(11L)))
                .thenReturn(List.of(new DraftView(UUID.randomUUID(), null, false, 4L, document, null)));

        ResponseStatusException failure = assertThrows(ResponseStatusException.class,
                () -> service.save(pendingOwner, new SaveDraftRequest(3L, document)));
        assertEquals(HttpStatus.CONFLICT, failure.getStatusCode());
    }
}
