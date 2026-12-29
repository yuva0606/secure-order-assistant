package com.example.order_mcp_server.order.controller;


import com.example.order_mcp_server.order.domain.Order;
import com.example.order_mcp_server.order.domain.OrderStatus;
import com.example.order_mcp_server.order.service.OrderService;
import com.example.order_mcp_server.security.CurrentUserProvider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderControllerTest {

    @Mock
    private OrderService orderService;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @InjectMocks
    private OrderController orderController;

    private final Long userId = 102L;

    @BeforeEach
    void setUp() {
        when(currentUserProvider.getCurrentUserId())
                .thenReturn(userId);
    }

    @Test
    void getMyOrders_shouldUseAuthenticatedUserId() {

        List<Order> orders = List.of(mock(Order.class));

        when(orderService.getMyOrders(userId))
                .thenReturn(orders);

        List<Order> result = orderController.getMyOrders();

        assertEquals(orders, result);
        verify(orderService).getMyOrders(userId);
    }

    @Test
    void getOrderByNumber_shouldUseAuthenticatedUserId() {

        String orderNumber = "ORD-1001";
        Order order = mock(Order.class);

        when(orderService.getOrderByNumber(orderNumber, userId))
                .thenReturn(order);

        Order result = orderController.getOrderByNumber(orderNumber);

        assertEquals(order, result);
        verify(orderService).getOrderByNumber(orderNumber, userId);
    }

    @Test
    void getOrdersByStatus_shouldUseAuthenticatedUserId() {

        OrderStatus status = OrderStatus.DELIVERED;
        List<Order> orders = List.of(mock(Order.class));

        when(orderService.getOrdersByStatus(status, userId))
                .thenReturn(orders);

        List<Order> result = orderController.getOrdersByStatus(status);

        assertEquals(orders, result);
        verify(orderService).getOrdersByStatus(status, userId);
    }

    @Test
    void getTotalOrderAmount_shouldUseAuthenticatedUserId() {

        BigDecimal total = new BigDecimal("1500.00");

        when(orderService.getTotalOrderAmount(userId))
                .thenReturn(total);

        BigDecimal result = orderController.getTotalOrderAmount();

        assertEquals(total, result);
        verify(orderService).getTotalOrderAmount(userId);
    }
}