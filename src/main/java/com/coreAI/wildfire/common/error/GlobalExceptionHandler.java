package com.coreAI.wildfire.common.error;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;
import java.util.Map;

/**
 * Controller'lardan çıkan bütün hataları tek yerde Problem Details'e (RFC 9457) çevirir:
 *   Content-Type: application/problem+json
 *   {"type":"about:blank","title":"Not Found","status":404,"detail":"Alert not found","instance":"/api/alerts/999"}
 *
 * ResponseEntityExceptionHandler'dan türüyor: Spring'in kendi hataları (bozuk JSON, yanlış parametre türü,
 * olmayan adres, desteklenmeyen metot...) da aynı biçimde dönsün.
 *
 * Not: Token'sız/yanlış token'lı istekler controller'a hiç ulaşmaz; onları SecurityProblemHandlers karşılar.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Bizim beklenen hatalarımız: kullanıcıya publicDetail, loga hiçbir şey (normal akışın parçası). */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ProblemDetail> handleApiException(ApiException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(e.getStatus(), e.getPublicDetail());
        ResponseEntity.BodyBuilder response = ResponseEntity.status(e.getStatus());

        // 429: standart Retry-After başlığı + uygulamanın geri sayım gösterebilmesi için gövdede de saniye
        if (e instanceof TooManyRequestsException tooMany) {
            response.header(HttpHeaders.RETRY_AFTER, String.valueOf(tooMany.getRetryAfterSeconds()));
            problem.setProperty("retryAfterSeconds", tooMany.getRetryAfterSeconds());
        }
        return response.body(problem);
    }

    /** Rol yetmiyor (10.5'teki kurallar). */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,
                "You do not have permission to perform this action");
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem);
    }

    /**
     * Beklenmeyen her şey (bug, veritabanı kopması...). Ayrıntı ve stack trace SADECE loga;
     * dışarıya genel bir cümle. Stack trace dışarı çıksaydı saldırgan kütüphane sürümlerini, sınıf adlarını,
     * hatta SQL'i görebilirdi.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception e, HttpServletRequest request) {
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), e);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected error occurred");
        return ResponseEntity.internalServerError().body(problem);
    }

    /** Olmayan adres. Spring'in mesajı ("No static resource ...") iç yapıyı anlatıyor; genel bir cümle yeterli. */
    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(NoResourceFoundException e,
                                                                    HttpHeaders headers, HttpStatusCode status,
                                                                    WebRequest request) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Resource not found"));
    }

    /**
     * @Valid başarısız (örn. boş şifre). Hangi alanın neden reddedildiğini söylüyoruz ki uygulama formda
     * gösterebilsin. Gönderilen DEĞERİ geri yazmıyoruz (şifre olabilir).
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        List<Map<String, String>> errors = e.getBindingResult().getFieldErrors().stream()
                .map(fe -> Map.of("field", fe.getField(),
                        "message", fe.getDefaultMessage() == null ? "invalid" : fe.getDefaultMessage()))
                .toList();

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");
        problem.setProperty("errors", errors); // JSON'da üst seviyede "errors": [...] olarak çıkar
        return ResponseEntity.badRequest().body(problem);
    }
}
