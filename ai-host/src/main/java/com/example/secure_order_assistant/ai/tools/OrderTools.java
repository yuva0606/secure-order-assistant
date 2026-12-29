package com.example.secure_order_assistant.ai.tools;

import com.example.secure_order_assistant.ai.dto.OrderLookupResult;
import com.example.secure_order_assistant.order.domain.Order;
import com.example.secure_order_assistant.order.domain.OrderStatus;
import com.example.secure_order_assistant.order.service.OrderService;
import com.example.secure_order_assistant.security.CurrentUserProvider;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class OrderTools {

    private final OrderService orderService;
    private final CurrentUserProvider currentUserProvider;

    public OrderTools(
            OrderService orderService,
            CurrentUserProvider currentUserProvider
    ) {
        this.orderService = orderService;
        this.currentUserProvider = currentUserProvider;
    }

    @Tool(description = "get the orders for the current logged in user")
    public List<Order> getMyOrders() {
        Long userId = currentUserProvider.getCurrentUserId();
        return orderService.getMyOrders(userId);
    }

    @Tool(description = "Get the Order by Order Number for the current logged in user")
    public OrderLookupResult getOrderByNumber(@ToolParam(description = "order number to retrieve the order") String orderNumber) {
        Long userId = currentUserProvider.getCurrentUserId();

        Order order = orderService.getOrderByNumber(orderNumber, userId);
        boolean found = order != null;
        String message = found ? "Order found" : "Order not found";

        return new OrderLookupResult(found, message, order);
    }

    @Tool(description = "get the orders by order status for the current logged in user")
    public List<Order> getOrdersByStatus(@ToolParam(description = "order status to retrieve the orders") OrderStatus status) {
        Long userId = currentUserProvider.getCurrentUserId();

        return orderService.getOrdersByStatus(status, userId);

    }

        @Tool(description = "Get the total amount spent on orders by the authenticated user, in INR")
    public BigDecimal getTotalOrderAmount() {
        Long userId = currentUserProvider.getCurrentUserId();

        return orderService.getTotalOrderAmount(userId);
    }


}
