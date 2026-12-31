package za.co.harbourops.product;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "stock_movements")
public class StockMovement {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @Enumerated(EnumType.STRING) @Column(name = "movement_type", nullable = false, length = 40)
    private StockMovementType movementType;
    @Column(name = "quantity_delta", nullable = false)
    private int quantityDelta;
    @Column(nullable = false, length = 300)
    private String reason;
    @Column(length = 100)
    private String reference;
    @Column(name = "recorded_by", nullable = false, length = 180)
    private String recordedBy;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected StockMovement() {}
    public StockMovement(Product product, StockMovementType movementType, int quantityDelta, String reason, String reference, String recordedBy) {
        this.product = product; this.movementType = movementType; this.quantityDelta = quantityDelta;
        this.reason = reason; this.reference = reference; this.recordedBy = recordedBy;
    }
    public UUID getId() { return id; }
    public Product getProduct() { return product; }
    public StockMovementType getMovementType() { return movementType; }
    public int getQuantityDelta() { return quantityDelta; }
    public String getReason() { return reason; }
    public String getReference() { return reference; }
    public String getRecordedBy() { return recordedBy; }
    public Instant getCreatedAt() { return createdAt; }
}
