package com.example.identity_server.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;

@Configuration
public class JwtTokenCustomizerConfig {

    @Bean
    public OAuth2TokenCustomizer<JwtEncodingContext> jwtTokenCustomizer() {

        return context -> {

            // 1. Customize Access Tokens
            if (OAuth2TokenType.ACCESS_TOKEN.equals(context.getTokenType())) {

                context.getClaims().audience(
                        List.of("order-mcp-server")
                );

                if (AuthorizationGrantType.CLIENT_CREDENTIALS.equals(
                        context.getAuthorizationGrantType())) {

                    context.getClaims().claim("token_type", "application");
                    return;
                }

                if (AuthorizationGrantType.AUTHORIZATION_CODE.equals(
                        context.getAuthorizationGrantType())
                        || AuthorizationGrantType.REFRESH_TOKEN.equals(
                        context.getAuthorizationGrantType())) {

                    AppUserDetails userDetails =
                            (AppUserDetails) context.getPrincipal().getPrincipal();

                    context.getClaims().claim(
                            "user_id",
                            userDetails.getUserId()
                    );
                }
            }

            // 2. Customize ID Tokens
            else if (new OAuth2TokenType(OidcParameterNames.ID_TOKEN)
                    .equals(context.getTokenType())) {

                if (AuthorizationGrantType.AUTHORIZATION_CODE.equals(
                        context.getAuthorizationGrantType())) {

                    AppUserDetails userDetails =
                            (AppUserDetails) context.getPrincipal().getPrincipal();

                    context.getClaims().claim(
                            "user_id",
                            userDetails.getUserId()
                    );
                }
            }
        };
    }
}
