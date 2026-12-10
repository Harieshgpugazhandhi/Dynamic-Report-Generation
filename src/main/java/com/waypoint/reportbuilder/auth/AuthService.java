package com.waypoint.reportbuilder.auth;

import com.waypoint.reportbuilder.entity.AppUser;
import com.waypoint.reportbuilder.repository.AppUserRepository;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Slf4j
public class AuthService {
    private final AppUserRepository users;
    private final SecretKey signingKey;
    private final long ttlMinutes;

    public AuthService(AppUserRepository users, @Value("${app.auth.jwt-secret-base64}") String secret,
            @Value("${app.auth.token-ttl-minutes:60}") long ttlMinutes) {
        this.users = users;
        this.signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.ttlMinutes = ttlMinutes;
    }

    @Transactional(readOnly = true)
    public TokenResponse issue(String email) {
        AppUser user = users.findByEmailIgnoreCaseAndActiveTrue(email).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unknown or inactive demo user"));
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(ttlMinutes * 60);
        Long accountId = user.getAccount() == null ? null : user.getAccount().getId();
        if (user.getAccount() != null && !"ACTIVE".equals(user.getAccount().getStatus()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Client account is suspended");
        String token = Jwts.builder().subject(user.getId().toString()).claim("role", user.getRole())
                .claim("accountId", accountId).claim("email", user.getEmail()).issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt)).signWith(signingKey).compact();
        log.info("demo_token_issued userId={} role={}", user.getId(), user.getRole());
        return new TokenResponse(token, "Bearer", ttlMinutes * 60);
    }

    @Transactional(readOnly = true)
    public AppPrincipal verify(String token) {
        var claims = Jwts.parser().verifyWith(signingKey).build().parseSignedClaims(token).getPayload();
        // JJWT rejects a past exp during parse. Also reject a token that has no
        // expiration claim.
        Date expiration = claims.getExpiration();
        if (expiration == null || !expiration.toInstant().isAfter(Instant.now())) {
            throw new JwtException("Token is expired");
        }
        Long userId = Long.valueOf(claims.getSubject());
        Object accountClaim = claims.get("accountId");
        Long accountId = accountClaim instanceof Number number ? number.longValue() : null;
        String role = claims.get("role", String.class);
        String email = claims.get("email", String.class);
        var principal = new AppPrincipal(userId, accountId, com.waypoint.reportbuilder.domain.UserRole.valueOf(role),
                email);
        assertCurrentIdentity(principal);
        return principal;
    }

    /**
     * Re-checks the persisted identity so disabled users or changed roles lose access immediately.
     */
    @Transactional(readOnly = true)
    public void assertCurrentIdentity(AppPrincipal principal) {
        AppUser current = users.findById(principal.userId())
                .orElseThrow(() -> new JwtException("Token subject no longer exists"));
        Long currentAccountId = current.getAccount() == null ? null : current.getAccount().getId();
        boolean accountSuspended = current.getAccount() != null && !"ACTIVE".equals(current.getAccount().getStatus());
        if (!current.isActive() || accountSuspended || !current.getRole().equals(principal.role().name())
                || !java.util.Objects.equals(currentAccountId, principal.accountId())) {
            throw new JwtException("Token identity is no longer active or current");
        }
    }
}
