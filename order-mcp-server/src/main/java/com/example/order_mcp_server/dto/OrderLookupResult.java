package com.example.order_mcp_server.dto;

import com.example.order_mcp_server.order.domain.Order;

public record OrderLookupResult(
        boolean found,
        String message,
        Order order
) {
}