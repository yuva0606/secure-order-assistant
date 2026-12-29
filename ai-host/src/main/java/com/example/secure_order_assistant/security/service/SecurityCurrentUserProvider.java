package com.example.secure_order_assistant.security.service;

import com.example.secure_order_assistant.security.CurrentUserProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class SecurityCurrentUserProvider implements CurrentUserProvider {

    @Override
    public Long getCurrentUserId() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (!(authentication instanceof OAuth2AuthenticationToken oauth2Token)) {
            throw new IllegalStateException("No authenticated OIDC user found");
        }

        Object userId = oauth2Token.getPrincipal().getAttribute("user_id");

        if (!(userId instanceof Number number)) {
            throw new IllegalStateException("User ID not found in OIDC principal");
        }

        return number.longValue();
    }
}
