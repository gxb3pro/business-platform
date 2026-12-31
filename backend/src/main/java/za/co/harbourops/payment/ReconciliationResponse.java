package za.co.harbourops.payment;
import java.math.BigDecimal;
public record ReconciliationResponse(int totalPayments, int successfulPayments, int failedPayments,
                                     BigDecimal successfulValue, BigDecimal failedValue) {}
