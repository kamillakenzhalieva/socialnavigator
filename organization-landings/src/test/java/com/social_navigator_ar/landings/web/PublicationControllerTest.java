package com.social_navigator_ar.landings.web;

import com.social_navigator_ar.landings.auth.*;
import com.social_navigator_ar.landings.landing.OwnerAccessService;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PublicationControllerTest {
    final JdbcTemplate db=mock(JdbcTemplate.class);
    final PublicationController controller=new PublicationController(db,new OwnerAccessService(db));
    LandingPrincipal principal(String status) { return new LandingPrincipal(new ProviderIdentity(12,"x@y.ru","Name","SPECIALIST",1L,"SPECIALIST",status,null,null,null,null)); }
    @Test void pendingCannotPublishButCanUnpublish() {
        assertThrows(AccessDeniedException.class,()->controller.publish(new PublicationController.PublishRequest("centre",1),principal("PENDING")));
        when(db.update(contains("published_revision_id=NULL"),eq(1L))).thenReturn(1);
        assertEquals(false,controller.unpublish(principal("PENDING")).get("published"));
    }
    @Test void verifiedCanPublishMatchingVersionAndStaleVersionIsRejected() {
        UUID landing=UUID.randomUUID();
        when(db.queryForList(contains("FOR UPDATE"),eq(1L))).thenReturn(List.of(Map.of("id",landing,"version",2L,"document","{}")));
        when(db.queryForObject(contains("max(revision_number)"),eq(Integer.class),eq(landing))).thenReturn(1);
        assertThrows(ResponseStatusException.class,()->controller.publish(new PublicationController.PublishRequest("centre",1),principal("VERIFIED")));
        assertEquals("/pages/centre",controller.publish(new PublicationController.PublishRequest("centre",2),principal("VERIFIED")).get("url"));
    }
}
