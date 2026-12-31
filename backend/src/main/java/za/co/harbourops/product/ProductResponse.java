package za.co.harbourops.product;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
public record ProductResponse(UUID id, String sku, String name, String description, BigDecimal unitPrice,
                              int quantityOnHand, int reorderLevel, boolean lowStock, Instant updatedAt) {
    static ProductResponse from(Product p) {
        return new ProductResponse(p.getId(), p.getSku(), p.getName(), p.getDescription(), p.getUnitPrice(),
                p.getQuantityOnHand(), p.getReorderLevel(), p.getQuantityOnHand() <= p.getReorderLevel(), p.getUpdatedAt());
    }
}
