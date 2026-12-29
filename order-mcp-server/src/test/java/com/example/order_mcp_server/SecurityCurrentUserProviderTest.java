package com.example.order_mcp_server;

import com.example.order_mcp_server.security.SecurityCurrentUserProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SecurityCurrentUserProviderTest {

    private final SecurityCurrentUserProvider provider =
            new SecurityCurrentUserProvider();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldReturnUserIdWhenJwtContainsUserId() {

        Jwt jwt = createJwt(Map.of("user_id", 101L));

        SecurityContextHolder.getContext()
                .setAuthentication(new JwtAuthenticationToken(jwt));

        Long userId = provider.getCurrentUserId();

        assertEquals(101L, userId);
    }

    @Test
    void shouldRejectJwtWithoutUserId() {

        Jwt jwt = createJwt(Map.of("token_type", "application"));

        SecurityContextHolder.getContext()
                .setAuthentication(new JwtAuthenticationToken(jwt));

        assertThrows(
                IllegalStateException.class,
                () -> provider.getCurrentUserId()
        );
    }

    @Test
    void shouldRejectMissingAuthentication() {

        SecurityContextHolder.clearContext();

        assertThrows(
                IllegalStateException.class,
                () -> provider.getCurrentUserId()
        );
    }

    private Jwt createJwt(Map<String, Object> claims) {

        return Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claims(existingClaims -> existingClaims.putAll(claims))
                .build();
    }

}
