package com.coreAI.wildfire.invite;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Davet kodu yönetimi. Bütün adresler sadece ADMIN'e açık (kural SecurityConfig'te). */
@RestController
@RequestMapping("/api/invites")
public class InviteController {

    private final InviteService inviteService;

    public InviteController(InviteService inviteService) {
        this.inviteService = inviteService;
    }

    // POST /api/invites {"role": "OPERATOR"} → 201 {"id", "code": "K7QM-2XPA", "role", "expiresAt"}
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InviteCreatedResponse create(@Valid @RequestBody CreateInviteRequest request, @AuthenticationPrincipal Jwt jwt) {
        return inviteService.create(request.role(), jwt.getSubject());
    }

    // GET /api/invites → son 30 günün kodları (tam kod yok, durumlarıyla)
    @GetMapping
    public List<InviteResponse> list() {
        return inviteService.list();
    }

    // DELETE /api/invites/5 → 204 (kod iptal edilir; kayıt geçmiş için kalır)
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable("id") long id, @AuthenticationPrincipal Jwt jwt) {
        inviteService.revoke(id, jwt.getSubject());
    }
}
