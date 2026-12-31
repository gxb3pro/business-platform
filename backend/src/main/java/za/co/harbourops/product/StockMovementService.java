package za.co.harbourops.product;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import za.co.harbourops.common.BadRequestException;
import za.co.harbourops.common.ConflictException;
import za.co.harbourops.common.NotFoundException;
import java.util.List;
import java.util.UUID;

@Service
public class StockMovementService {
    private final StockMovementRepository movements;
    private final ProductRepository products;
    public StockMovementService(StockMovementRepository movements, ProductRepository products) {
        this.movements = movements; this.products = products;
    }

    @Transactional(readOnly = true)
    public List<StockMovementResponse> list() {
        return movements.findTop100ByOrderByCreatedAtDesc().stream().map(StockMovementResponse::from).toList();
    }

    @Transactional
    public StockMovementResponse record(StockMovementRequest request) {
        Product product = products.findLockedById(request.productId())
                .orElseThrow(() -> new NotFoundException("Product not found"));
        int delta = switch (request.movementType()) {
            case RECEIVED, CUSTOMER_RETURN, MANUAL_ADJUSTMENT_INCREASE -> request.quantity();
            case DAMAGED, MANUAL_ADJUSTMENT_DECREASE -> -request.quantity();
            default -> throw new BadRequestException("This movement type is recorded automatically by HarbourOps");
        };
        if (product.getQuantityOnHand() + delta < 0) throw new ConflictException("Stock cannot become negative");
        product.setQuantityOnHand(product.getQuantityOnHand() + delta);
        StockMovement movement = new StockMovement(product, request.movementType(), delta,
                request.reason().trim(), request.reference(), currentUser());
        return StockMovementResponse.from(movements.save(movement));
    }

    @Transactional
    public void recordSystem(Product product, StockMovementType type, int delta, String reason, String reference) {
        movements.save(new StockMovement(product, type, delta, reason, reference, currentUser()));
    }

    private String currentUser() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null ? "system" : auth.getName();
    }
}
