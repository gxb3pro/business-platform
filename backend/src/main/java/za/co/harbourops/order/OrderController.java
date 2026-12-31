package za.co.harbourops.order;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import za.co.harbourops.payment.PaymentRequest;
import za.co.harbourops.payment.PaymentResponse;
import za.co.harbourops.payment.PaymentService;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orders;
    private final PaymentService payments;
    public OrderController(OrderService orders, PaymentService payments) { this.orders = orders; this.payments = payments; }

    @GetMapping public List<OrderResponse> list() { return orders.list(); }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@Valid @RequestBody CreateOrderRequest request) { return orders.create(request); }

    @PutMapping("/{orderId}")
    public OrderResponse update(@PathVariable UUID orderId, @Valid @RequestBody CreateOrderRequest request) {
        return orders.update(orderId, request);
    }

    @PostMapping("/{orderId}/payments")
    public PaymentResponse simulatePayment(@PathVariable UUID orderId,
                                           @RequestHeader("Idempotency-Key") String idempotencyKey,
                                           @Valid @RequestBody PaymentRequest request) {
        return payments.simulate(orderId, idempotencyKey, request);
    }
}
