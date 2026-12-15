package com.coreAI.wildfire.auth;

import com.coreAI.wildfire.user.User;
import com.coreAI.wildfire.user.UserRepository;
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

    /** GET /api/auth/me cevabı: token kime ait (ad soyad 15. adımda eklendi; eski kullanıcılarda null) */
    public record MeResponse(String username, String role, String firstName, String lastName) {}

    private final AuthService authService;
    private final RegistrationService registrationService;
    private final UserRepository userRepository;
    private final PasswordResetService passwordResetService;

    public AuthController(AuthService authService, RegistrationService registrationService, UserRepository userRepository,
                          PasswordResetService passwordResetService) {
        this.authService = authService;
        this.registrationService = registrationService;
        this.userRepository = userRepository;
        this.passwordResetService = passwordResetService;
    }

    // POST /api/auth/register {"firstName","lastName","inviteCode","password"} → 201 + kullanıcı adı + token'lar
    // Herkese açık; kimliği davet kodu kanıtlar. IP sınırı girişle ortak.
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(@Valid @RequestBody RegisterRequest request, HttpServletRequest httpRequest) {
        return registrationService.register(request, httpRequest.getRemoteAddr());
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

    // POST /api/auth/change-password {"currentPassword","newPassword"} → giriş ister; diğer cihazlar düşer, bu cihaza yeni token çifti
    @PostMapping("/change-password")
    public TokenResponse changePassword(@Valid @RequestBody ChangePasswordRequest request, @AuthenticationPrincipal Jwt jwt) {
        return authService.changePassword(jwt.getSubject(), request);
    }

    // POST /api/auth/reset-password {"username","code","newPassword"} → herkese açık; kimliği admin'in verdiği kod kanıtlar
    @PostMapping("/reset-password")
    public TokenResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request, HttpServletRequest httpRequest) {
        return passwordResetService.reset(request, httpRequest.getRemoteAddr());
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
        // Kullanıcı ActiveUserCheck'ten geçti (var ve etkin); ad soyad için bir sorgu
        User user = userRepository.findByUsername(jwt.getSubject()).orElse(null);
        return new MeResponse(jwt.getSubject(), jwt.getClaimAsString("role"),
                user == null ? null : user.getFirstName(), user == null ? null : user.getLastName());
    }
}
