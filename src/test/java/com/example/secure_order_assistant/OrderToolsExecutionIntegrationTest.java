package com.example.secure_order_assistant;

import com.example.secure_order_assistant.ai.tools.OrderTools;
import com.example.secure_order_assistant.order.service.OrderService;
import com.example.secure_order_assistant.security.CurrentUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

import java.util.List;

@ExtendWith(MockitoExtension.class)
public class OrderToolsExecutionIntegrationTest {

    @Mock
    private ChatModel chatModel;

    @Mock
    private OrderService orderService;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @InjectMocks
    private OrderTools orderTools;

    private ChatClient chatClient;

    @BeforeEach
    void setUp() {
        chatClient = ChatClient.builder(chatModel).build();
    }

    @Test
    void shouldExecuteToolCall() {
        AssistantMessage toolCallMessage = AssistantMessage.builder()
                .toolCalls(List.of(
                        new AssistantMessage.ToolCall(
                                "call-1",
                                "function",
                                "getMyOrders",
                                "{}"
                        )
                ))
                .build();

        ChatResponse toolCallResponse =
                new ChatResponse(List.of(new Generation(toolCallMessage)));


    }


}
