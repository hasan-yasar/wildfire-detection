package com.coreAI.wildfire.user;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Kullanıcı yönetimi. Bütün adresler sadece ADMIN'e açık (kural SecurityConfig'te). */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // POST /api/users  {"username": "ali", "password": "...", "role": "OPERATOR"}  → 201 Created
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateUserRequest request, @AuthenticationPrincipal Jwt jwt) {
        return userService.create(request, jwt.getSubject());
    }

    // GET /api/users → bütün kullanıcılar
    @GetMapping
    public List<UserResponse> list() {
        return userService.list();
    }

    // PATCH /api/users/5 {"enabled": false} → güncellenmiş kullanıcı (kendini değiştiremez: 400)
    @PatchMapping("/{id}")
    public UserResponse update(@PathVariable("id") long id, @Valid @RequestBody UpdateUserRequest request,
                               @AuthenticationPrincipal Jwt jwt) {
        return userService.setEnabled(id, request.enabled(), jwt.getSubject());
    }

    // DELETE /api/users/5 → 204 (kalıcı; kendini silemez: 400)
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") long id, @AuthenticationPrincipal Jwt jwt) {
        userService.delete(id, jwt.getSubject());
    }
}
