package com.example.order_mcp_server.tools;

import com.example.order_mcp_server.dto.OrderLookupResult;
import com.example.order_mcp_server.order.domain.Order;
import com.example.order_mcp_server.order.domain.OrderStatus;
import com.example.order_mcp_server.order.service.OrderService;
import com.example.order_mcp_server.security.SecurityCurrentUserProvider;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

@Component
public class OrderTools {

    private final OrderService orderService;
        private final SecurityCurrentUserProvider securityCurrentUserProvider;

    public OrderTools(
            OrderService orderService,
            SecurityCurrentUserProvider securityCurrentUserProvider
    ) {
        this.orderService = orderService;
        this.securityCurrentUserProvider = securityCurrentUserProvider;
    }

    @Tool(description = "get the orders for the current logged in user")
    public List<Order> getMyOrders() {
        System.out.println("Test - " + LocalDateTime.now());
        return orderService.getMyOrders(securityCurrentUserProvider.getCurrentUserId());
    }

    @Tool(description = "Get the Order by Order Number for the current logged in user")
    public OrderLookupResult getOrderByNumber(@ToolParam(description = "order number to retrieve the order") String orderNumber) {

        Order order = orderService.getOrderByNumber(orderNumber, securityCurrentUserProvider.getCurrentUserId());
        boolean found = order != null;
        String message = found ? "Order found" : "Order not found";

        return new OrderLookupResult(found, message, order);
    }

    @Tool(description = "get the orders by order status for the current logged in user")
    public List<Order> getOrdersByStatus(@ToolParam(description = "order status to retrieve the orders") OrderStatus status) {

        return orderService.getOrdersByStatus(status, securityCurrentUserProvider.getCurrentUserId());

    }

        @Tool(description = "Get the total amount spent on orders by the authenticated user, in INR")
    public BigDecimal getTotalOrderAmount() {

        return orderService.getTotalOrderAmount(securityCurrentUserProvider.getCurrentUserId());
    }


}
