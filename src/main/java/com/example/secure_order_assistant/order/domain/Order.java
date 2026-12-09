package com.example.secure_order_assistant.order.domain;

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
