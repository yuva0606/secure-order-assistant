package com.example.secure_order_assistant.ai.controller;

import com.example.secure_order_assistant.ai.dto.AiChatRequest;
import com.example.secure_order_assistant.ai.tools.OrderTools;
import com.example.secure_order_assistant.security.CurrentUserProvider;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.session.SessionAttributes;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.session.advisor.SessionMemoryAdvisor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiChatClientController {

    private final ChatClient chatClient;
    private final OrderTools orderTools;
    private final CurrentUserProvider currentUserProvider;
    private final SyncMcpToolCallbackProvider mcpToolCallbacks;

    public AiChatClientController(ChatClient chatClient, OrderTools orderTools, CurrentUserProvider currentUserProvider, SyncMcpToolCallbackProvider mcpToolCallbacks) {
        this.chatClient = chatClient;
        this.orderTools = orderTools;
        this.currentUserProvider = currentUserProvider;
        this.mcpToolCallbacks = mcpToolCallbacks;
    }

    @PostMapping("/chat")
    public String aiChat(@RequestBody AiChatRequest aiChatRequest) {
        Long userId = currentUserProvider.getCurrentUserId();
        String sessionId = userId + ":" + aiChatRequest.conversationId();
        return chatClient
                .prompt()
                .user(aiChatRequest.query())
//                .tools(orderTools)
//                .tools(mcpToolCallbacks.getToolCallbacks())
                .tools(mcpToolCallbacks)
                .advisors(a -> a.param(
                        SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY,
                        sessionId
                ).param(SessionMemoryAdvisor.SESSION_METADATA_CONTEXT_KEY,
                        Map.of(
                                SessionAttributes.PRINCIPAL_NAME,
                                String.valueOf(userId),
                                "title",
                                generateChatTitle(aiChatRequest.query())
                        ))
                )
                .call()
                .content();
    }

    private String generateChatTitle(String query) {
        String title = query.strip().replaceAll("\\s+", " ");

        return title.length() > 50
                ? title.substring(0, 47) + "..."
                : title;
    }
}
