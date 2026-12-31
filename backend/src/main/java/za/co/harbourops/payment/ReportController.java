package za.co.harbourops.payment;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final PaymentService payments;
    public ReportController(PaymentService payments) { this.payments = payments; }
    @GetMapping("/reconciliation") public ReconciliationResponse reconciliation() { return payments.reconcile(); }
}
