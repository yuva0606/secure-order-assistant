package com.example.secure_order_assistant.order.service;

import com.example.secure_order_assistant.order.domain.Order;
import com.example.secure_order_assistant.order.domain.OrderStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class OrderService {

    private final List<Order> orders = List.of(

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
                    OrderStatus.PLACED),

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

    public List<Order> getMyOrders(Long userId) {

        return orders.stream()
                .filter(order -> order.userId().equals(userId))
                .toList();

    }

    public Order getOrderByNumber(String orderNumber, Long userId) {

        Order order1 =  orders.stream()
                .filter(order -> order.orderNumber().equals(orderNumber) && Objects.equals(order.userId(), userId))
                .findFirst()
                .orElse(null);

        return order1;
    }

    public List<Order> getOrdersByStatus(OrderStatus status, Long userId) {

        return orders.stream()
                .filter(order -> order.status().equals(status) && order.userId().equals(userId))
                .toList();
    }

    public BigDecimal getTotalOrderAmount(Long userId) {

        return getMyOrders(userId).stream().map(Order::totalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

}