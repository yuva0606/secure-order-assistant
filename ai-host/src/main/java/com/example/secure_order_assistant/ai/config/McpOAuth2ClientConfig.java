package com.example.secure_order_assistant.ai.config;

import java.util.Map;

import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.modern.client.McpClient;
import io.modelcontextprotocol.modern.client.transport.McpHttpRequestCustomizer;

import org.springframework.ai.mcp.customizer.McpClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;

@Configuration
public class McpOAuth2ClientConfig {

    @Bean
    public McpClientCustomizer<McpClient.SyncBuilder> syncClientCustomizer() {

        return (name, builder) -> {

            if ("order-server".equals(name)) {

                Authentication authentication =
                        SecurityContextHolder.getContext().getAuthentication();

                McpTransportContext context =
                        McpTransportContext.create(
                                Map.of("authentication", authentication)
                        );

                builder.transportContextProvider(() -> context);
            }
        };
    }

    @Bean
    public McpHttpRequestCustomizer requestCustomizer(
            OAuth2AuthorizedClientManager clientManager) {

        System.out.println("MCP HTTP REQUEST CUSTOMIZER INVOKED");

        return McpHttpRequestCustomizer.fromSync(
                (request, headers, context) -> {

                    Authentication authentication =
                            (Authentication) context.get("authentication");

                    OAuth2AuthorizeRequest authorizeRequest =
                            OAuth2AuthorizeRequest
                                    .withClientRegistrationId("identity-server")
                                    .principal(authentication)
                                    .build();

                    OAuth2AuthorizedClient authorizedClient =
                            clientManager.authorize(authorizeRequest);

                    if (authorizedClient == null) {
                        throw new IllegalStateException(
                                "Unable to obtain OAuth2 access token"
                        );
                    }

                    headers.set(
                            "Authorization",
                            "Bearer " + authorizedClient.getAccessToken().getTokenValue()
                    );
                }
        );
    }
}