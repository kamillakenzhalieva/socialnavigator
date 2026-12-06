package com.social_navigator_ar.landings.auth;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SharedSessionReaderTest {
    @Test
    void decodesTheBase64CookieUsedByTheMainService() {
        String sessionId = "70acf607-3b74-4c4c-9cc0-5751e345c169";
        String cookie = Base64.getEncoder().encodeToString(sessionId.getBytes(StandardCharsets.UTF_8));
        assertEquals(sessionId, SharedSessionReader.decodeSessionId(cookie).orElseThrow());
        assertTrue(SharedSessionReader.decodeSessionId("invalid-session").isEmpty());
    }

    @Test
    void malformedCookieNeverQueriesTheDatabase() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        assertTrue(new SharedSessionReader(jdbc).resolve("not-base64").isEmpty());
        verifyNoInteractions(jdbc);
    }
}
