package com.example.chichi.global.exception;

import com.example.chichi.domain.page.PageController;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
@ControllerAdvice(assignableTypes = PageController.class)
public class ViewExceptionHandler {

    @ExceptionHandler(Exception.class)
    public String handleException(Exception e, Model model, HttpServletRequest request) {
        log.debug("[APP] [ViewExceptionHandler] [Exception] [{}] url = {}, message = {}", e.getClass().getSimpleName(), request.getRequestURI(), e.getMessage());
        model.addAttribute("status", 500);
        return "error";
    }
}
