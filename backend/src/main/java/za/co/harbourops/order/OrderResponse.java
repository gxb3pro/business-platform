package za.co.harbourops.order;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
public record OrderResponse(UUID id, String orderNumber, UUID customerId, String customerName,
                            OrderStatus status, BigDecimal totalAmount, Instant createdAt,
                            List<OrderItemResponse> items) {
    static OrderResponse from(SalesOrder order) {
        return new OrderResponse(order.getId(), order.getOrderNumber(), order.getCustomer().getId(),
                order.getCustomer().getName(), order.getStatus(), order.getTotalAmount(), order.getCreatedAt(),
                order.getItems().stream().map(OrderItemResponse::from).toList());
    }
}
