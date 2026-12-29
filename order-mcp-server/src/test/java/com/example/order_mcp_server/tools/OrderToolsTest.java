package com.example.order_mcp_server.tools;

import com.example.order_mcp_server.dto.OrderLookupResult;
import com.example.order_mcp_server.order.domain.Order;
import com.example.order_mcp_server.order.domain.OrderStatus;
import com.example.order_mcp_server.order.service.OrderService;
import com.example.order_mcp_server.security.SecurityCurrentUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderToolsTest {

    private OrderService orderService;
    private SecurityCurrentUserProvider userProvider;
    private OrderTools orderTools;

    @BeforeEach
    void setUp() {
        orderService = mock(OrderService.class);
        userProvider = mock(SecurityCurrentUserProvider.class);

        orderTools = new OrderTools(orderService, userProvider);

        when(userProvider.getCurrentUserId()).thenReturn(101L);
    }

    @Test
    void shouldReturnOrdersForAuthenticatedUser() {

        List<Order> orders = List.of(
                new Order(
                        1L, 101L, "ORD-1001",
                        LocalDateTime.now(),
                        new BigDecimal("1500.00"),
                        OrderStatus.DELIVERED
                )
        );

        when(orderService.getMyOrders(101L)).thenReturn(orders);

        List<Order> result = orderTools.getMyOrders();

        assertEquals(orders, result);
        verify(orderService).getMyOrders(101L);
    }

    @Test
    void shouldReturnOrderByNumberForAuthenticatedUser() {

        Order order = new Order(
                1L, 101L, "ORD-1001",
                LocalDateTime.now(),
                new BigDecimal("1500.00"),
                OrderStatus.DELIVERED
        );

        when(orderService.getOrderByNumber("ORD-1001", 101L))
                .thenReturn(order);

        OrderLookupResult result = orderTools.getOrderByNumber("ORD-1001");

        assertTrue(result.found());
        assertEquals(order, result.order());

        verify(orderService).getOrderByNumber("ORD-1001", 101L);
    }

    @Test
    void shouldReturnOrdersByStatusForAuthenticatedUser() {

        List<Order> orders = List.of(
                new Order(
                        1L, 101L, "ORD-1001",
                        LocalDateTime.now(),
                        new BigDecimal("1500.00"),
                        OrderStatus.DELIVERED
                )
        );

        when(orderService.getOrdersByStatus(OrderStatus.DELIVERED, 101L))
                .thenReturn(orders);

        List<Order> result =
                orderTools.getOrdersByStatus(OrderStatus.DELIVERED);

        assertEquals(orders, result);

        verify(orderService)
                .getOrdersByStatus(OrderStatus.DELIVERED, 101L);
    }

    @Test
    void shouldReturnTotalOrderAmountForAuthenticatedUser() {

        BigDecimal total = new BigDecimal("4800.00");

        when(orderService.getTotalOrderAmount(101L))
                .thenReturn(total);

        BigDecimal result = orderTools.getTotalOrderAmount();

        assertEquals(total, result);

        verify(orderService).getTotalOrderAmount(101L);
    }
}