package com.social_navigator_ar.landings.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.social_navigator_ar.landings.media.MediaStorage;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PublicPageControllerTest {
    final JdbcTemplate db=mock(JdbcTemplate.class);
    final MediaStorage storage=mock(MediaStorage.class);
    final PublicPageController controller=new PublicPageController(db,new ObjectMapper(),storage);
    @Test void onlyReferencedImageFromPublishedVerifiedPageIsServed() throws Exception {
        UUID id=UUID.randomUUID();
        String json="{\"theme\":\"violet\",\"blocks\":[{\"type\":\"hero\",\"visible\":true,\"data\":{\"title\":\"Test\",\"coverMediaId\":\""+id+"\"}}]}";
        when(db.queryForList(contains("p.verification_status='VERIFIED'"),eq(String.class),eq("centre"))).thenReturn(List.of(json));
        when(db.queryForList(contains("FROM landings.media_asset"),eq("centre"),eq(id))).thenReturn(List.of(Map.of("storage_key","1/image.png","mime_type","image/png")));
        when(storage.read("1/image.png")).thenReturn(new byte[]{1,2});
        assertTrue(controller.page("centre").getBody().contains("#663dbd"));
        assertTrue(controller.page("centre").getBody().contains("/pages/centre/media/"+id));
        assertArrayEquals(new byte[]{1,2},controller.media("centre",id).getBody());
        assertThrows(ResponseStatusException.class,()->controller.media("centre",UUID.randomUUID()));
    }
    @Test void previewAndPublicationUseTheSameSectionMarkup() throws Exception {
        String json = """
                {"theme":"graphite","accent":"#123456","radius":"sharp","blocks":[
                  {"type":"faq","visible":true,"layout":"variant-1","spacing":"compact","background":"tint",
                   "data":{"title":"Помощь","items":[{"title":"Вопрос","description":"Ответ"}]}},
                  {"type":"quote","visible":false,"data":{"text":"hidden quote"}}]}
                """;
        when(db.queryForList(contains("p.verification_status='VERIFIED'"),eq(String.class),eq("centre"))).thenReturn(List.of(json));
        String preview = controller.preview(new ObjectMapper().readTree(json)).get("html");
        assertEquals(preview,controller.page("centre").getBody());
        assertTrue(preview.contains("faq variant-1 bg-tint pad-compact"));
        assertTrue(preview.contains("<summary>Вопрос</summary>"));
        assertTrue(preview.contains("--accent:#123456;--radius:2px"));
        assertFalse(preview.contains("hidden quote"));
    }
    @Test void unpublishedOrUnverifiedPageIsNotFound() {
        when(db.queryForList(anyString(),eq(String.class),eq("hidden"))).thenReturn(List.of());
        assertThrows(ResponseStatusException.class,()->controller.page("hidden"));
    }
}
