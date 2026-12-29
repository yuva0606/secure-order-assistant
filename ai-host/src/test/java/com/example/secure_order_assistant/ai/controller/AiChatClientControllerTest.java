package com.example.secure_order_assistant.ai.controller;

import com.example.secure_order_assistant.ai.dto.AiChatRequest;
import com.example.secure_order_assistant.ai.tools.OrderTools;
import com.example.secure_order_assistant.security.CurrentUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;

import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AiChatClientControllerTest {

    private ChatClient chatClient;
    private CurrentUserProvider currentUserProvider;
    private SyncMcpToolCallbackProvider mcpToolCallbacks;
    private AiChatClientController controller;

    @BeforeEach
    void setUp() {
        // ChatClient uses a fluent API, so deep stubs mock its chained calls.
        chatClient = mock(ChatClient.class, RETURNS_DEEP_STUBS);
        currentUserProvider = mock(CurrentUserProvider.class);
        mcpToolCallbacks = mock(SyncMcpToolCallbackProvider.class);

        controller = new AiChatClientController(
                chatClient,
                mock(OrderTools.class),
                currentUserProvider,
                mcpToolCallbacks
        );

        when(currentUserProvider.getCurrentUserId()).thenReturn(101L);
    }

    @Test
    void aiChatShouldUseAuthenticatedUserAndReturnAssistantResponse() {
        AiChatRequest request = new AiChatRequest(
                "Show me my recent orders",
                "conversation-1"
        );

        when(chatClient.prompt()
                .user("Show me my recent orders")
                .tools(any(SyncMcpToolCallbackProvider.class))
                .advisors(any(Consumer.class))
                .call()
                .content())
                .thenReturn("You have three recent orders.");

        String response = controller.aiChat(request);

        assertEquals("You have three recent orders.", response);

        verify(currentUserProvider).getCurrentUserId();
        verify(chatClient.prompt(), times(2))
                .user("Show me my recent orders");
    }

    @Test
    void aiChatShouldStopWhenAuthenticatedUserCannotBeResolved() {
        AiChatRequest request = new AiChatRequest(
                "Show me my recent orders",
                "conversation-1"
        );

        when(currentUserProvider.getCurrentUserId())
                .thenThrow(new IllegalStateException(
                        "No authenticated OIDC user found"
                ));

        assertThrows(
                IllegalStateException.class,
                () -> controller.aiChat(request)
        );

        verifyNoInteractions(chatClient, mcpToolCallbacks);
    }
}