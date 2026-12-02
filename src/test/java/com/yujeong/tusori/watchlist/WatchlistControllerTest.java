package com.yujeong.tusori.watchlist;

import com.yujeong.tusori.auth.AuthSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class WatchlistControllerTest {

    private final AuthSupport auth = mock(AuthSupport.class);
    private final WatchlistService service = mock(WatchlistService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new WatchlistController(service, auth)).build();

    @Test
    void 기존프론트등록삭제응답형식을유지한다() throws Exception {
        var bookmark = new WatchlistService.Bookmark("005930", 10L, 1L);
        when(auth.getUserId("Bearer token")).thenReturn(1L);
        when(service.add(1L, "005930")).thenReturn(bookmark);
        when(service.remove(1L, "005930")).thenReturn(bookmark);

        mvc.perform(post("/fastapi/sic/{sector}/{code}", "반도체", "005930")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("005930"))
                .andExpect(jsonPath("$.interest_id").value(10))
                .andExpect(jsonPath("$.user_id").value(1));

        mvc.perform(delete("/fastapi/sic/{sector}/{code}", "반도체", "005930")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.interest_id").value(10));

        verify(service).add(1L, "005930");
        verify(service).remove(1L, "005930");
    }

    @Test
    void 조회는토큰의회원번호로만수행한다() throws Exception {
        when(auth.getUserId("Bearer token")).thenReturn(1L);
        when(service.findAll(1L)).thenReturn(List.of(
                new WatchlistService.Bookmark("005930", 10L, 1L)));

        mvc.perform(get("/springboot/watchlist").param("user_id", "2")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].user_id").value(1));

        verify(service).findAll(1L);
    }

    @Test
    void 인증정보가없으면거부한다() throws Exception {
        when(auth.getUserId(null)).thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        mvc.perform(get("/springboot/watchlist")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }
}
