package com.example.secure_order_assistant;

import com.example.secure_order_assistant.ai.tools.OrderTools;
import com.example.secure_order_assistant.order.domain.Order;
import com.example.secure_order_assistant.order.domain.OrderStatus;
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
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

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

    private final List<Order> expectedOrders = List.of(

            // User 101
            new Order(1L, 101L, "ORD-1001",
                    LocalDateTime.now().minusDays(10),
                    new BigDecimal("1500.00"),
                    OrderStatus.DELIVERED),

            new Order(2L, 101L, "ORD-1002",
                    LocalDateTime.now().minusDays(3),
                    new BigDecimal("2500.00"),
                    OrderStatus.SHIPPED),

            new Order(3L, 101L, "ORD-1003",
                    LocalDateTime.now().minusDays(1),
                    new BigDecimal("800.00"),
                    OrderStatus.PLACED)

    );

    @BeforeEach
    void setUp() {
        when(chatModel.getOptions())
                .thenReturn(OpenAiChatOptions.builder().build());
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

            AssistantMessage finalMessage = new AssistantMessage("you have three orders.");
            ChatResponse finalResponse = new ChatResponse(List.of(new Generation(finalMessage)));

            when(chatModel.call(any(Prompt.class))).thenReturn(toolCallResponse, finalResponse);

            when(currentUserProvider.getCurrentUserId())
                    .thenReturn(101L);

            when(orderService.getMyOrders(101L))
                    .thenReturn(expectedOrders);

            assertEquals("you have three orders.", chatClient.prompt()
                    .user("show me my orders")
                    .tools(orderTools)
                    .call()
                    .content()
            );

            verify(chatModel, times(2)).call(any(Prompt.class));

            verify(currentUserProvider).getCurrentUserId();

            verify(orderService).getMyOrders(101L);
        }


}
