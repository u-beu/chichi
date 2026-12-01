package com.example.chichi.global.exception;

import com.example.chichi.domain.recommend.service.RecommendService;
import com.example.chichi.domain.song.service.SongService;
import com.example.chichi.domain.user.service.UserService;
import com.example.chichi.domain.page.PageController;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.example.chichi.global.exception.ExceptionType.SERVER_ERROR;
import static com.example.chichi.global.exception.ExceptionType.USER_NOT_FOUND;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 두 핸들러가 실제 요청에서 적용 대상별로 올바르게 동작하는지 검증한다. (standalone MockMvc, Spring 컨텍스트 없음)
 */
@ExtendWith(MockitoExtension.class)
class ExceptionAdviceScopeTest {
    @Mock
    SongService songService;

    @Mock
    RecommendService recommendService;

    @Mock
    UserService userService;

    MockMvc mockMvc;

    @RestController
    static class ThrowingRestController {
        @GetMapping("/test/unexpected")
        String unexpected() {
            throw new IllegalStateException("boom");
        }

        @GetMapping("/test/api")
        String api() {
            throw new ApiException(USER_NOT_FOUND);
        }
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new PageController(songService, recommendService, userService), new ThrowingRestController())
                .setControllerAdvice(new RestExceptionHandler(), new ViewExceptionHandler())
                .build();
    }

    /**
     * [목적] REST 컨트롤러의 예기치 못한 예외가 HTML 뷰가 아닌 SERVER_ERROR JSON으로 응답되는지 확인한다.
     */
    @Test
    @DisplayName("REST 컨트롤러의 예기치 못한 예외는 SERVER_ERROR JSON으로 응답한다.")
    void restController_unexpectedException() throws Exception {
        mockMvc.perform(get("/test/unexpected"))
                .andExpect(status().is(SERVER_ERROR.getHttpStatus().value()))
                .andExpect(jsonPath("$.status").value("fail"))
                .andExpect(jsonPath("$.message").value(SERVER_ERROR.getMessage()));
    }

    /**
     * [목적] REST 컨트롤러의 ApiException이 예외 타입의 상태 코드와 메시지로 응답되는지 확인한다.
     */
    @Test
    @DisplayName("REST 컨트롤러의 ApiException은 예외 타입의 상태 코드와 메시지로 응답한다.")
    void restController_apiException() throws Exception {
        mockMvc.perform(get("/test/api"))
                .andExpect(status().is(USER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.message").value(USER_NOT_FOUND.getMessage()));
    }

    /**
     * [목적] PageController의 예외는 JSON이 아닌 error 뷰로 처리되는지 확인한다.
     */
    @Test
    @DisplayName("PageController의 예외는 error 뷰와 status 500으로 처리한다.")
    void pageController_exception() throws Exception {
        Authentication authentication = new UsernamePasswordAuthenticationToken("user", null, List.of());
        given(userService.isGuest(authentication)).willThrow(new IllegalStateException("boom"));

        mockMvc.perform(get("/").principal(authentication))
                .andExpect(forwardedUrl("error"))
                .andExpect(model().attribute("status", 500));
    }
}
