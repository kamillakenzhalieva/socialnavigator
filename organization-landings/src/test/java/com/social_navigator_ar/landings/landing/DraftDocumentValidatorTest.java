package com.social_navigator_ar.landings.landing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DraftDocumentValidatorTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final DraftDocumentValidator validator = new DraftDocumentValidator(mapper, jdbc);

    @Test
    void acceptsStructuredDraftWithoutMedia() throws Exception {
        JsonNode document = mapper.readTree("""
                {"schemaVersion":1,"theme":"blue","blocks":[
                  {"id":"hero-1","type":"hero","visible":true,"data":{"title":"Мой центр"}},
                  {"id":"services-1","type":"services","visible":false,"data":{"items":[]}}
                ]}
                """);
        assertTrue(validator.validateAndSerialize(document, 11L).contains("Мой центр"));
    }

    @Test
    void rejectsMediaFromAnotherProvider() throws Exception {
        UUID mediaId = UUID.randomUUID();
        JsonNode document = mapper.readTree("""
                {"schemaVersion":1,"theme":"teal","blocks":[
                  {"id":"hero-1","type":"hero","visible":true,
                   "data":{"logoMediaId":"%s"}}
                ]}
                """.formatted(mediaId));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(mediaId), eq(11L)))
                .thenReturn(0);
        assertThrows(ResponseStatusException.class,
                () -> validator.validateAndSerialize(document, 11L));
        verify(jdbc).queryForObject(anyString(), eq(Integer.class), eq(mediaId), eq(11L));
    }

    @Test
    void rejectsDuplicateBlockIdsAndUnsupportedTheme() throws Exception {
        JsonNode duplicate = mapper.readTree("""
                {"schemaVersion":1,"theme":"blue","blocks":[
                  {"id":"same","type":"about","visible":true,"data":{}},
                  {"id":"same","type":"methods","visible":true,"data":{}}
                ]}
                """);
        JsonNode theme = mapper.readTree("""
                {"schemaVersion":1,"theme":"unknown","blocks":[]}
                """);
        assertThrows(ResponseStatusException.class,
                () -> validator.validateAndSerialize(duplicate, 11L));
        assertThrows(ResponseStatusException.class,
                () -> validator.validateAndSerialize(theme, 11L));
    }
}
