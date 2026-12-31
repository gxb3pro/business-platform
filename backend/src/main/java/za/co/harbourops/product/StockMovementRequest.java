package za.co.harbourops.product;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record StockMovementRequest(@NotNull UUID productId, @NotNull StockMovementType movementType,
        @Min(1) int quantity, @NotBlank @Size(max = 300) String reason, @Size(max = 100) String reference) {}
