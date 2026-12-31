package za.co.harbourops.payment;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
public record PaymentResponse(UUID id, UUID orderId, String orderNumber, String customerName, String reference,
                              BigDecimal amount, PaymentStatus status, Instant createdAt) {
    static PaymentResponse from(Payment payment) {
        return new PaymentResponse(payment.getId(), payment.getOrder().getId(), payment.getOrder().getOrderNumber(),
                payment.getOrder().getCustomer().getName(), payment.getReference(), payment.getAmount(),
                payment.getStatus(), payment.getCreatedAt());
    }
}
