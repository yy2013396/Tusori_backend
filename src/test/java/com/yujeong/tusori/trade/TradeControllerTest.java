package com.yujeong.tusori.trade;

import com.yujeong.tusori.auth.AuthSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TradeControllerTest {

    private final AuthSupport auth = mock(AuthSupport.class);
    private final TradeService service = mock(TradeService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new TradeController(auth, service)).build();

    @Test
    void 프론트가보낸가격을체결가격으로전달하지않는다() throws Exception {
        when(auth.getUserId("Bearer token")).thenReturn(1L);
        when(service.order(1L, "005930", 2, Trade.Side.BUY))
                .thenReturn(new TradeService.TradeResult(9_800_000L, 100_000L, 2, 100_000L));

        mvc.perform(post("/springboot/sic/buy").param("code", "005930")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":1,\"amount\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available_assets").value(9_800_000))
                .andExpect(jsonPath("$.data.average_purchase").value(100_000))
                .andExpect(jsonPath("$.data.reserves").value(2))
                .andExpect(jsonPath("$.data.executed_price").value(100_000));

        verify(service).order(1L, "005930", 2, Trade.Side.BUY);
    }

    @Test
    void 인증이없으면주문을처리하지않는다() throws Exception {
        when(auth.getUserId(null)).thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        mvc.perform(post("/springboot/sic/sell").param("code", "005930")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":100000,\"amount\":1}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void 주문수량이0이면거부한다() throws Exception {
        mvc.perform(post("/springboot/sic/buy").param("code", "005930")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":100000,\"amount\":0}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
