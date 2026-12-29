package com.example.secure_order_assistant.order.controller;


import com.example.secure_order_assistant.order.domain.Order;
import com.example.secure_order_assistant.order.domain.OrderStatus;
import com.example.secure_order_assistant.order.service.OrderService;
import com.example.secure_order_assistant.security.CurrentUserProvider;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final CurrentUserProvider currentUserProvider;

    public OrderController(OrderService orderService, CurrentUserProvider currentUserProvider) {
        this.orderService = orderService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping
    public List<Order> getMyOrders(Authentication authentication) {
        return orderService.getMyOrders(currentUserProvider.getCurrentUserId());
    }

    @GetMapping("/{orderNumber}")
    public Order getOrderByNumber(
            @PathVariable String orderNumber,
            Authentication authentication) {

        Order order = orderService.getOrderByNumber(orderNumber, currentUserProvider.getCurrentUserId());

        if (order == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Order not found");
        }

        return order;
    }

    @GetMapping("/status/{status}")
    public List<Order> getOrdersByStatus(
            @PathVariable OrderStatus status,
            Authentication authentication) {

        return orderService.getOrdersByStatus(status, currentUserProvider.getCurrentUserId());
    }

    @GetMapping("/total")
    public BigDecimal getTotalOrderAmount(Authentication authentication) {
        return orderService.getTotalOrderAmount(currentUserProvider.getCurrentUserId());
    }
}
