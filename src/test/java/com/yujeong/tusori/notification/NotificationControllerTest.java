package com.yujeong.tusori.notification;

import com.yujeong.tusori.auth.AuthSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class NotificationControllerTest {

    private final AuthSupport auth = mock(AuthSupport.class);
    private final NotificationService service = mock(NotificationService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new NotificationController(auth, service)).build();

    @Test
    void 로그인직후알림요청은일반JSON응답을반환한다() throws Exception {
        when(auth.getUserId("Bearer token")).thenReturn(1L);
        when(service.status(1L)).thenReturn(new NotificationService.Status(2));

        mvc.perform(get("/springboot/notification/").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(2));
    }

    @Test
    void 기존프론트알림목록응답은배열형식을유지한다() throws Exception {
        when(auth.getUserId("Bearer token")).thenReturn(1L);
        when(service.history(1L)).thenReturn(List.of(new NotificationService.History(
                10L, "005930 1주 매수 체결", false, Instant.parse("2026-12-02T03:00:00Z"))));

        mvc.perform(get("/springboot/notification/history").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].content").value("005930 1주 매수 체결"))
                .andExpect(jsonPath("$[0].read").value(false))
                .andExpect(jsonPath("$[0].createdAt").exists());
    }

    @Test
    void 읽음처리는토큰회원의알림에대해서만요청한다() throws Exception {
        when(auth.getUserId("Bearer token")).thenReturn(1L);
        when(service.markRead(1L, 10L)).thenReturn(new NotificationService.History(
                10L, "매수 체결", true, Instant.now()));

        mvc.perform(patch("/springboot/notification/10/read")
                        .header("Authorization", "Bearer token").param("user_id", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
        verify(service).markRead(1L, 10L);
    }

    @Test
    void 인증정보가없으면알림조회와읽음처리를거부한다() throws Exception {
        when(auth.getUserId(null)).thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        mvc.perform(get("/springboot/notification/history")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/springboot/notification/10/read")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }
}
