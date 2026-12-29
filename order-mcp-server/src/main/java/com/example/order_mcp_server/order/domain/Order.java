package com.example.order_mcp_server.order.domain;

import com.example.order_mcp_server.order.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Order(
        Long id,
        Long userId,
        String orderNumber,
        LocalDateTime orderDate,
        BigDecimal totalAmount,
        OrderStatus status
) {
}
