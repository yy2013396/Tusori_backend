package com.yujeong.tusori.mypage;

import com.yujeong.tusori.auth.AuthSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PortfolioControllerTest {

    private final AuthSupport auth = mock(AuthSupport.class);
    private final PortfolioService service = mock(PortfolioService.class);
    private final PortfolioSnapshot snapshots = mock(PortfolioSnapshot.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
            new PortfolioController(auth, service, snapshots)).build();

    @Test
    void 기존마이페이지응답키를유지한다() throws Exception {
        when(auth.getUserId("Bearer token")).thenReturn(7L);
        var user = new PortfolioService.UserInfo(7L, "투설이", null, 10000000L, 10000000L, 0);
        var interest = new PortfolioService.Interest("005930", "삼성전자", "미분류", "70000",
                100, BigDecimal.ONE, 70000, 71000, 69000, 1000, "미제공");
        when(service.mypage(7L)).thenReturn(new PortfolioService.MyPage(
                user, List.of(interest), List.of(), List.of(), List.of()));

        mvc.perform(get("/fastapi/mypage").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user_info.user_id").value(7))
                .andExpect(jsonPath("$.interest_stocks[0].Code").value("005930"))
                .andExpect(jsonPath("$.interest_stocks[0].Close").value("70000"))
                .andExpect(jsonPath("$.sell_records").isArray())
                .andExpect(jsonPath("$.buy_records").isArray())
                .andExpect(jsonPath("$.save_stocks").isArray());
    }

    @Test
    void 초기화는토큰회원번호를사용한다() throws Exception {
        when(auth.getUserId("Bearer token")).thenReturn(7L);

        mvc.perform(delete("/springboot/user").header("Authorization", "Bearer token")
                        .param("user_id", "99"))
                .andExpect(status().isOk());
        verify(snapshots).reset(7L);
        verify(snapshots, never()).reset(99L);
    }
}
