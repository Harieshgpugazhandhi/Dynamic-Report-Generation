package com.waypoint.reportbuilder.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.waypoint.reportbuilder.entity.Account;
import com.waypoint.reportbuilder.entity.AppUser;
import com.waypoint.reportbuilder.repository.AppUserRepository;
import io.jsonwebtoken.JwtException;
import java.util.Base64;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthServiceTest {
    private final AppUserRepository users = mock(AppUserRepository.class);
    private final AuthService auth = new AuthService(users,
            Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes()), 60);
    private AppUser travelAdmin;

    @BeforeEach
    void setUp() {
        Account account = new Account();
        account.setId(1L);
        account.setStatus("ACTIVE");
        travelAdmin = new AppUser();
        travelAdmin.setId(11L);
        travelAdmin.setAccount(account);
        travelAdmin.setRole("TRAVEL_ADMIN");
        travelAdmin.setEmail("travel.admin@northwind.test");
        travelAdmin.setActive(true);
        when(users.findByEmailIgnoreCaseAndActiveTrue("travel.admin@northwind.test"))
                .thenReturn(Optional.of(travelAdmin));
        when(users.findById(11L)).thenAnswer(invocation -> Optional.of(travelAdmin));
    }

    @Test
    void issuesAndVerifiesTokenAgainstCurrentDatabaseIdentity() {
        TokenResponse response = auth.issue("travel.admin@northwind.test");
        AppPrincipal principal = auth.verify(response.accessToken());
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(principal.userId()).isEqualTo(11L);
        assertThat(principal.accountId()).isEqualTo(1L);
    }

    @Test
    void expiredTokenIsRejected() {
        AuthService shortLived = new AuthService(users,
                Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes()), 0);
        String token = shortLived.issue("travel.admin@northwind.test").accessToken();
        assertThatThrownBy(() -> shortLived.verify(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void roleChangesInvalidateAlreadyIssuedTokens() {
        String token = auth.issue("travel.admin@northwind.test").accessToken();
        travelAdmin.setRole("FINANCE");
        assertThatThrownBy(() -> auth.verify(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void suspendingTheAccountInvalidatesAlreadyIssuedTokens() {
        String token = auth.issue("travel.admin@northwind.test").accessToken();
        travelAdmin.getAccount().setStatus("SUSPENDED");
        assertThatThrownBy(() -> auth.verify(token)).isInstanceOf(JwtException.class);
    }
}
