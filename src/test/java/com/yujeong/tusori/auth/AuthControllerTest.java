package com.yujeong.tusori.auth;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthControllerTest {

    @Test
    void 로그인응답에액세스토큰을포함한다() throws Exception {
        AuthService service = mock(AuthService.class);
        when(service.login("code")).thenReturn(new AuthService.LoginResponse(1L, "투설이", "token"));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new AuthController(service)).build();

        mvc.perform(post("/springboot/user/kakao").param("code", "code"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.nickname").value("투설이"))
                .andExpect(jsonPath("$.data.accessToken").value("token"));
    }
}
