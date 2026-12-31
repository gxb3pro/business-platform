package za.co.harbourops.payment;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import za.co.harbourops.common.BadRequestException;
import za.co.harbourops.common.ConflictException;
import za.co.harbourops.common.NotFoundException;
import za.co.harbourops.order.OrderRepository;
import za.co.harbourops.order.OrderStatus;
import za.co.harbourops.order.OrderItem;
import za.co.harbourops.order.SalesOrder;
import za.co.harbourops.product.Product;
import java.util.UUID;
import java.math.BigDecimal;
import java.util.List;

@Service
public class PaymentService {
    private final PaymentRepository payments;
    private final OrderRepository orders;
    private final za.co.harbourops.product.StockMovementService movements;

    public PaymentService(PaymentRepository payments, OrderRepository orders, za.co.harbourops.product.StockMovementService movements) {
        this.payments = payments; this.orders = orders; this.movements = movements;
    }


    @Transactional(readOnly = true)
    public List<PaymentResponse> list() {
        return payments.findAllByOrderByCreatedAtDesc().stream().map(PaymentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ReconciliationResponse reconcile() {
        List<Payment> all = payments.findAll();
        BigDecimal successValue = all.stream().filter(p -> p.getStatus() == PaymentStatus.SUCCEEDED)
                .map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal failedValue = all.stream().filter(p -> p.getStatus() == PaymentStatus.FAILED)
                .map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        int successful = (int) all.stream().filter(p -> p.getStatus() == PaymentStatus.SUCCEEDED).count();
        int failed = (int) all.stream().filter(p -> p.getStatus() == PaymentStatus.FAILED).count();
        return new ReconciliationResponse(all.size(), successful, failed, successValue, failedValue);
    }

    @Transactional
    public PaymentResponse simulate(UUID orderId, String idempotencyKey, PaymentRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
            throw new BadRequestException("Idempotency-Key header is required and must be at most 100 characters");
        }

        var previousAttempt = payments.findByIdempotencyKey(idempotencyKey);
        if (previousAttempt.isPresent()) {
            Payment existing = previousAttempt.get();
            if (!existing.getOrder().getId().equals(orderId)) {
                throw new ConflictException("This idempotency key has already been used for another order");
            }
            return PaymentResponse.from(existing);
        }

        SalesOrder order = orders.findLockedById(orderId)
                .orElseThrow(() -> new NotFoundException("Order not found"));
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new ConflictException("Only orders awaiting payment can be paid");
        }

        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setAmount(order.getTotalAmount());
        payment.setIdempotencyKey(idempotencyKey);
        payment.setReference("SIM-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase());

        if (request.simulateFailure()) {
            payment.setStatus(PaymentStatus.FAILED);
            order.setStatus(OrderStatus.PAYMENT_FAILED);
            // Order creation reserved stock. A failed payment releases that stock.
            for (OrderItem item : order.getItems()) {
                Product product = item.getProduct();
                product.setQuantityOnHand(product.getQuantityOnHand() + item.getQuantity());
                movements.recordSystem(product, za.co.harbourops.product.StockMovementType.PAYMENT_FAILED_RELEASE, item.getQuantity(), "Stock reservation released after payment failure", order.getOrderNumber());
            }
        } else {
            payment.setStatus(PaymentStatus.SUCCEEDED);
            order.setStatus(OrderStatus.PAID);
        }

        return PaymentResponse.from(payments.save(payment));
    }
}
