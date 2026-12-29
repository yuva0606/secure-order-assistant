package com.example.order_mcp_server.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class SecurityCurrentUserProvider implements CurrentUserProvider {

    @Override
    public Long getCurrentUserId() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null ||
                !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new IllegalStateException("No authenticated JWT principal found");
        }

        Object userId = jwt.getClaim("user_id");

        if (!(userId instanceof Number number)) {
            throw new IllegalStateException(
                    "Authenticated token does not contain a valid user_id"
            );
        }

        return number.longValue();
    }
}
