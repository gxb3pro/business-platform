package za.co.harbourops.payment;
/** simulateFailure exists only to demonstrate both outcomes; no real funds move. */
public record PaymentRequest(boolean simulateFailure) {}
