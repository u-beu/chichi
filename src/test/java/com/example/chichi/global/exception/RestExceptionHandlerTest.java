package com.example.chichi.global.exception;

import com.example.chichi.global.ApiResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import static com.example.chichi.global.exception.ExceptionType.SERVER_ERROR;
import static com.example.chichi.global.exception.ExceptionType.USER_NOT_FOUND;
import static org.assertj.core.api.Assertions.assertThat;

class RestExceptionHandlerTest {
    private final RestExceptionHandler handler = new RestExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    /**
     * [목적] ApiException이 예외 타입의 상태 코드와 메시지로 변환되는지 확인한다.
     */
    @Test
    @DisplayName("ApiException은 예외 타입의 상태 코드와 메시지를 응답한다.")
    void handleApiException() {
        ResponseEntity<ApiResponse<String>> response = handler.handleApiException(new ApiException(USER_NOT_FOUND), request);

        assertThat(response.getStatusCode().value()).isEqualTo(USER_NOT_FOUND.getHttpStatus().value());
        assertThat(response.getBody().message()).isEqualTo(USER_NOT_FOUND.getMessage());
        assertThat(response.getBody().status()).isEqualTo("fail");
    }

    /**
     * [목적] 예기치 못한 예외가 SERVER_ERROR JSON으로 변환되는지 확인한다.
     */
    @Test
    @DisplayName("예기치 못한 예외는 SERVER_ERROR JSON을 응답한다.")
    void handleException() {
        ResponseEntity<ApiResponse<String>> response = handler.handleException(new RuntimeException("boom"), request);

        assertThat(response.getStatusCode().value()).isEqualTo(SERVER_ERROR.getHttpStatus().value());
        assertThat(response.getBody().message()).isEqualTo(SERVER_ERROR.getMessage());
    }
}
