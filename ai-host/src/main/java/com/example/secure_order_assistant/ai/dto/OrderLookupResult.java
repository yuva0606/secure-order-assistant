package com.example.secure_order_assistant.ai.dto;

import com.example.secure_order_assistant.order.domain.Order;

public record OrderLookupResult(
        boolean found,
        String message,
        Order order
) {
}
