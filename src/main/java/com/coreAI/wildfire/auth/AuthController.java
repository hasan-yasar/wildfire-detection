package com.coreAI.wildfire.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /** GET /api/auth/me cevabı: token kime ait */
    public record MeResponse(String username, String role) {}

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // POST /api/auth/login  {"username": "...", "password": "..."}  → herkese açık
    // @Valid: LoginRequest'teki @NotBlank/@Size kuralları burada kontrol edilir (uymazsa 400)
    @PostMapping("/login")
    // getRemoteAddr: TCP bağlantısının gerçek adresi. X-Forwarded-For başlığına BİLEREK bakmıyoruz:
    // o başlığı istemci istediği gibi yazabilir ve her denemede farklı IP uydurarak sınırı atlatırdı.
    public TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return authService.login(request, httpRequest.getRemoteAddr());
    }

    // POST /api/auth/refresh  {"refreshToken": "..."}  → yeni access + YENİ refresh token (eskisi artık geçersiz)
    // Herkese açık: access token'ın süresi dolmuş olabilir, kimliği refresh token kanıtlıyor
    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request);
    }

    // POST /api/auth/logout  {"refreshToken": "..."}  → 204, bu cihazdaki oturum kapanır
    // Token geçersiz olsa da 204: geçerli olup olmadığını dışarıya söylemiyoruz
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request);
    }

    // GET /api/auth/me → geçerli token ister. Spring token'ı doğrulayıp içindeki bilgileri buraya verir.
    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal Jwt jwt) {
        return new MeResponse(jwt.getSubject(), jwt.getClaimAsString("role"));
    }
}
