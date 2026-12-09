package com.example.secure_order_assistant;

import com.example.secure_order_assistant.ai.tools.OrderTools;
import com.example.secure_order_assistant.order.domain.Order;
import com.example.secure_order_assistant.order.domain.OrderStatus;
import com.example.secure_order_assistant.order.service.OrderService;
import com.example.secure_order_assistant.security.CurrentUserProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class OrderToolsTest {

    @Mock
    private OrderService orderService;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @InjectMocks
    private OrderTools orderTools;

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

    @Test
    void shouldReturnOrdersForCurrentUser() {
        when(currentUserProvider.getCurrentUserId())
                .thenReturn(101L);

        when(orderService.getMyOrders(101L))
                .thenReturn(expectedOrders);

        List<Order> actualOrders = orderTools.getMyOrders();

        assertEquals(expectedOrders, actualOrders);

        verify(orderService).getMyOrders(101L);
    }
}
