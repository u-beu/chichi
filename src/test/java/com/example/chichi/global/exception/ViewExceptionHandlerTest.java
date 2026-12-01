package com.example.chichi.global.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;

import static org.assertj.core.api.Assertions.assertThat;

class ViewExceptionHandlerTest {
    private final ViewExceptionHandler handler = new ViewExceptionHandler();

    /**
     * [목적] 뷰 요청의 예외가 error 뷰와 500 상태로 처리되는지 확인한다.
     */
    @Test
    @DisplayName("뷰 요청의 예외는 error 뷰와 status 500을 반환한다.")
    void handleException() {
        Model model = new ExtendedModelMap();

        String view = handler.handleException(new RuntimeException("boom"), model, new MockHttpServletRequest());

        assertThat(view).isEqualTo("error");
        assertThat(model.getAttribute("status")).isEqualTo(500);
    }
}
