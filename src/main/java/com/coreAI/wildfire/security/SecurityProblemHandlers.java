package com.coreAI.wildfire.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Güvenlik filtresinde reddedilen istekler (token yok, token geçersiz/süresi dolmuş, rol yetmiyor)
 * controller'a hiç ulaşmaz, bu yüzden @RestControllerAdvice onları göremez. Burada aynı Problem Details
 * biçiminde cevap yazıyoruz.
 *
 * Spring'in Bearer işleyicilerini (delegate) de çağırıyoruz: onlar durum kodunu ve standart
 * "WWW-Authenticate: Bearer ..." başlığını ayarlıyor; biz sadece gövdeyi ekliyoruz.
 */
@Component
public class SecurityProblemHandlers {

    private final JsonMapper jsonMapper;
    private final BearerTokenAuthenticationEntryPoint bearerEntryPoint = new BearerTokenAuthenticationEntryPoint();
    private final BearerTokenAccessDeniedHandler bearerAccessDenied = new BearerTokenAccessDeniedHandler();

    public SecurityProblemHandlers(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    /** 401: kimlik doğrulanamadı */
    public AuthenticationEntryPoint authenticationEntryPoint() {
        return (request, response, exception) -> {
            bearerEntryPoint.commence(request, response, exception);
            write(request, response, HttpStatus.UNAUTHORIZED, detailFor(request));
        };
    }

    /** 403: kimlik doğru ama yetki yok */
    public AccessDeniedHandler accessDeniedHandler() {
        return (request, response, exception) -> {
            bearerAccessDenied.handle(request, response, exception);
            write(request, response, HttpStatus.FORBIDDEN, "You do not have permission to perform this action");
        };
    }

    // Başlık hiç yoksa "giriş gerekli", varsa "token'ın geçersiz" (mobil uygulama ikinci durumda refresh dener)
    private static String detailFor(HttpServletRequest request) {
        return request.getHeader("Authorization") == null
                ? "Authentication required"
                : "Invalid or expired access token";
    }

    private void write(HttpServletRequest request, HttpServletResponse response,
                       HttpStatus status, String detail) throws IOException {
        // GlobalExceptionHandler ile aynı alanlar. "type" yok: RFC 9457'ye göre yoksa "about:blank" demek
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", status.getReasonPhrase());
        body.put("status", status.value());
        body.put("detail", detail);
        body.put("instance", request.getRequestURI());

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(jsonMapper.writeValueAsString(body));
    }
}
