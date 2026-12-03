package com.social_navigator_ar.digest.web.page;

import com.social_navigator_ar.digest.exception.BusinessException;
import com.social_navigator_ar.digest.exception.NotFoundException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Ошибки на Thymeleaf-страницах дайджеста: 404 и 403 вместо «белой» 500.
 */
@ControllerAdvice(basePackages = "com.social_navigator_ar.digest.web.page")
public class PageExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String notFound(NotFoundException ex, Model model) {
        model.addAttribute("code", HttpServletResponse.SC_NOT_FOUND);
        model.addAttribute("title", "Не найдено");
        model.addAttribute("message", ex.getMessage());
        return "digest/error";
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String forbidden(org.springframework.security.access.AccessDeniedException ex, Model model) {
        model.addAttribute("code", HttpServletResponse.SC_FORBIDDEN);
        model.addAttribute("title", "Доступ запрещён");
        model.addAttribute("message", ex.getMessage() == null
                ? "Недостаточно прав для этого раздела."
                : ex.getMessage());
        return "digest/error";
    }

    @ExceptionHandler(BusinessException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public String business(BusinessException ex, Model model) {
        model.addAttribute("code", HttpServletResponse.SC_CONFLICT);
        model.addAttribute("title", "Действие невозможно");
        model.addAttribute("message", ex.getMessage());
        return "digest/error";
    }
}
