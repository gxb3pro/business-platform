package za.co.harbourops.product;
import jakarta.validation.constraints.Min;
public record StockAdjustmentRequest(@Min(1) int quantity, String reason) {}
