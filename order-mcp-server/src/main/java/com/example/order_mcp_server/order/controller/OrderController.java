package com.example.order_mcp_server.order.controller;


import com.example.order_mcp_server.order.domain.Order;
import com.example.order_mcp_server.order.domain.OrderStatus;
import com.example.order_mcp_server.order.service.OrderService;
import com.example.order_mcp_server.security.CurrentUserProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final CurrentUserProvider currentUserProvider;

    public OrderController(
            OrderService orderService,
            CurrentUserProvider currentUserProvider) {

        this.orderService = orderService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping
    public List<Order> getMyOrders() {
        return orderService.getMyOrders(
                currentUserProvider.getCurrentUserId());
    }

    @GetMapping("/{orderNumber}")
    public Order getOrderByNumber(
            @PathVariable String orderNumber) {

        Order order = orderService.getOrderByNumber(
                orderNumber,
                currentUserProvider.getCurrentUserId());

        if (order == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Order not found");
        }

        return order;
    }

    @GetMapping("/status/{status}")
    public List<Order> getOrdersByStatus(
            @PathVariable OrderStatus status) {

        return orderService.getOrdersByStatus(
                status,
                currentUserProvider.getCurrentUserId());
    }

    @GetMapping("/total")
    public BigDecimal getTotalOrderAmount() {
        return orderService.getTotalOrderAmount(
                currentUserProvider.getCurrentUserId());
    }
}
