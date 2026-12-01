package com.example.chichi.domain.page;

import com.example.chichi.domain.recommend.service.RecommendService;
import com.example.chichi.domain.song.service.SongService;
import com.example.chichi.domain.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;

@ExtendWith(MockitoExtension.class)
class PageControllerTest {
    @Mock
    SongService songService;

    @Mock
    RecommendService recommendService;

    @Mock
    UserService userService;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new PageController(songService, recommendService, userService))
                .build();
    }

    /**
     * [목적] GUEST 사용자가 메인 페이지에 접근하면 register 뷰로 안내되는지 확인한다.
     */
    @Test
    @DisplayName("GUEST 사용자가 메인 페이지에 접근하면 register 뷰를 반환한다.")
    void index_guest() throws Exception {
        Authentication authentication = new UsernamePasswordAuthenticationToken("guest", null, List.of());
        given(userService.isGuest(authentication)).willReturn(true);

        mockMvc.perform(get("/").principal(authentication))
                .andExpect(forwardedUrl("register"));
    }
}
