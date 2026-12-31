package za.co.harbourops.product;

import java.time.Instant;
import java.util.UUID;

public record StockMovementResponse(UUID id, UUID productId, String productName, String sku,
        StockMovementType movementType, int quantityDelta, String reason, String reference,
        String recordedBy, Instant createdAt) {
    static StockMovementResponse from(StockMovement m) {
        return new StockMovementResponse(m.getId(), m.getProduct().getId(), m.getProduct().getName(),
                m.getProduct().getSku(), m.getMovementType(), m.getQuantityDelta(), m.getReason(),
                m.getReference(), m.getRecordedBy(), m.getCreatedAt());
    }
}
