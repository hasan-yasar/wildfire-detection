package com.coreAI.wildfire.security;

import com.coreAI.wildfire.user.User;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

/** Kısa ömürlü access token (JWT) üretir. Doğrulamayı Spring'in JwtDecoder'ı yapar (SecurityConfig). */
@Service
public class TokenService {

    /** Üretilen token ve kaç saniye geçerli olduğu */
    public record AccessToken(String value, long expiresInSeconds) {}

    private final JwtEncoder jwtEncoder;
    private final JwtProperties props;

    public TokenService(JwtEncoder jwtEncoder, JwtProperties props) {
        this.jwtEncoder = jwtEncoder;
        this.props = props;
    }

    public AccessToken issueAccessToken(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.issuer())                          // "iss": kim üretti
                .subject(user.getUsername())                     // "sub": kimin için (handledBy buradan gelecek)
                .issuedAt(now)                                   // "iat"
                .expiresAt(now.plus(props.accessTokenTtl()))     // "exp": 15 dk sonra geçersiz
                .id(UUID.randomUUID().toString())                // "jti": her token'ın benzersiz numarası
                .claim("role", user.getRole().name())            // Yetki kontrolü için: "ADMIN" / "OPERATOR"
                .build();

        // Başlıkta algoritmayı açıkça belirtiyoruz: {"alg":"HS256"}
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(token, props.accessTokenTtl().toSeconds());
    }
}
