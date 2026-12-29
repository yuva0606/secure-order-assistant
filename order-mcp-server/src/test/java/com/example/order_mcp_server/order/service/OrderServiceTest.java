package com.example.order_mcp_server.order.service;

import com.example.order_mcp_server.order.domain.Order;
import com.example.order_mcp_server.order.domain.OrderStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrderServiceTest {

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService();
    }

    @Test
    void shouldReturnOnlyAuthenticatedUsersOrders() {

        List<Order> user101Orders = orderService.getMyOrders(101L);

        assertEquals(3, user101Orders.size());

        assertTrue(user101Orders.stream()
                .allMatch(order -> order.userId().equals(101L)));
    }

    @Test
    void shouldNotReturnAnotherUsersOrders() {

        List<Order> user101Orders = orderService.getMyOrders(101L);

        assertFalse(user101Orders.stream()
                .anyMatch(order -> order.userId().equals(102L)));
    }

    @Test
    void shouldNotReturnAnotherUsersOrderByNumber() {

        Order result = orderService.getOrderByNumber("ORD-VERIFY-102", 101L);

        assertNull(result);
    }

    @Test
    void shouldReturnOrderWhenItBelongsToAuthenticatedUser() {

        Order result = orderService.getOrderByNumber("ORD-VERIFY-102", 102L);

        assertNotNull(result);
        assertEquals(102L, result.userId());
    }

    @Test
    void shouldFilterOrdersByStatusAndUserId() {

        List<Order> orders =
                orderService.getOrdersByStatus(OrderStatus.DELIVERED, 101L);

        assertEquals(1, orders.size());

        assertTrue(orders.stream()
                .allMatch(order -> order.userId().equals(101L)));
    }

    @Test
    void shouldCalculateTotalOnlyForAuthenticatedUser() {

        BigDecimal total = orderService.getTotalOrderAmount(101L);

        assertEquals(new BigDecimal("4800.00"), total);
    }

    @Test
    void shouldNotIncludeAnotherUsersOrdersInTotal() {

        BigDecimal user101Total = orderService.getTotalOrderAmount(101L);
        BigDecimal user102Total = orderService.getTotalOrderAmount(102L);

        assertNotEquals(user101Total, user102Total);
    }
}
