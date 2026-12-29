package com.example.secure_order_assistant;

import com.example.secure_order_assistant.ai.dto.OrderLookupResult;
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
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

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

    private final List<Order> expectedOrders2 = List.of(

            // User 102
            new Order(4L, 102L, "ORD-2001",
                    LocalDateTime.now().minusDays(7),
                    new BigDecimal("3000.00"),
                    OrderStatus.DELIVERED),

            new Order(5L, 102L, "ORD-2002",
                    LocalDateTime.now().minusDays(2),
                    new BigDecimal("1200.00"),
                    OrderStatus.CONFIRMED)
    );

    private final Order expectedOrder3 = new Order(4L, 102L, "ORD-2001",
            LocalDateTime.now().minusDays(7),
            new BigDecimal("3000.00"),
            OrderStatus.DELIVERED);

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

    @Test
    void shouldReturnNoOrders() {
        when(currentUserProvider.getCurrentUserId()).thenReturn(103L);
        when(orderService.getMyOrders(103L)).thenReturn(List.of());

        List<Order> actualOrders = orderTools.getMyOrders();

        assertEquals(0, actualOrders.size());

        verify(orderService).getMyOrders(103L);
    }

    @Test
    void shouldNotFetchOrdersWhenUserIsUnauthenticated() {
        when(currentUserProvider.getCurrentUserId()).thenThrow(new IllegalStateException("No authenticated user found"));

        assertThrows(IllegalStateException.class, () -> orderTools.getMyOrders());

        verify(orderService, never()).getMyOrders(anyLong());

        verify(currentUserProvider).getCurrentUserId();
    }

    @Test
    void discoverTools() {
        ToolCallback[] toolCallbacks =  ToolCallbacks.from(orderTools);

        assertEquals(4, toolCallbacks.length);

        for (ToolCallback tcb : toolCallbacks) {
            System.out.println(tcb.getToolDefinition().description());
            System.out.println(tcb.getToolDefinition().name());
        }
    }

    @Test
    void shouldThrowDataAccessException() {
        when(currentUserProvider.getCurrentUserId()).thenReturn(103L);
        when(orderService.getMyOrders(103L)).thenThrow(new DataAccessResourceFailureException("Database Unavailable"));

        assertThrows(DataAccessException.class, () -> orderTools.getMyOrders());

        verify(orderService).getMyOrders(103L);
    }

    @Test
    void shouldReturnOrderForAuthenticatedUser() {
        when(currentUserProvider.getCurrentUserId()).thenReturn(102L);
        when(orderService.getOrderByNumber("ORD-2001", 102L))
                .thenReturn(expectedOrder3);

        OrderLookupResult result = orderTools.getOrderByNumber("ORD-2001");

        assertTrue(result.found());
        assertEquals("Order found", result.message());
        assertEquals(expectedOrder3, result.order());

        verify(orderService).getOrderByNumber("ORD-2001", 102L);
    }

    @Test
    void shouldReturnOrderNotFound() {
        when(currentUserProvider.getCurrentUserId()).thenReturn(101L);
        when(orderService.getOrderByNumber("ORD-2001", 101L)).thenReturn(null);

        OrderLookupResult result = orderTools.getOrderByNumber("ORD-2001");

        assertNull(result.order());
        assertFalse(result.found());
        assertEquals("Order not found", result.message());

        verify(orderService).getOrderByNumber("ORD-2001", 101L);
        verify(currentUserProvider).getCurrentUserId();
    }

    @Test
    void shouldReturnOrdersByStatus() {

        List<Order> expectedOrders = List.of(new Order(2L, 101L, "ORD-1002",
                LocalDateTime.now().minusDays(3),
                new BigDecimal("2500.00"),
                OrderStatus.SHIPPED));

        when(currentUserProvider.getCurrentUserId()).thenReturn(101L);

        when(orderService.getOrdersByStatus(OrderStatus.SHIPPED, 101L))
                .thenReturn(expectedOrders);

        List<Order> actualOrders =
                orderTools.getOrdersByStatus(OrderStatus.SHIPPED);

        assertEquals(expectedOrders, actualOrders);

        verify(currentUserProvider).getCurrentUserId();
        verify(orderService).getOrdersByStatus(OrderStatus.SHIPPED, 101L);
    }

    @Test
    void shouldReturnTotalOrderAmount() {
        when(currentUserProvider.getCurrentUserId()).thenReturn(101L);

        BigDecimal expectedAmount = new BigDecimal("4800.00");

        when(orderService.getTotalOrderAmount(101L))
                .thenReturn(expectedAmount);

        BigDecimal actualAmount = orderTools.getTotalOrderAmount();

        assertEquals(expectedAmount, actualAmount);

        verify(currentUserProvider).getCurrentUserId();
        verify(orderService).getTotalOrderAmount(101L);
    }
}
