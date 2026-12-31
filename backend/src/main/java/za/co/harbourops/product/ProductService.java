package za.co.harbourops.product;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import za.co.harbourops.common.ConflictException;
import za.co.harbourops.common.NotFoundException;
import java.util.List;
import java.util.UUID;

@Service
public class ProductService {
    private final ProductRepository products;
    private final StockMovementService movements;
    public ProductService(ProductRepository products, StockMovementService movements) { this.products = products; this.movements = movements; }

    @Transactional(readOnly = true)
    public List<ProductResponse> list() {
        return products.findAll().stream().filter(Product::isActive).map(ProductResponse::from).toList();
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        if (products.findBySkuIgnoreCase(request.sku().trim()).isPresent()) {
            throw new ConflictException("A product with this SKU already exists");
        }
        Product product = new Product();
        product.setSku(request.sku().trim().toUpperCase());
        product.setName(request.name().trim());
        product.setDescription(request.description());
        product.setUnitPrice(request.unitPrice());
        product.setQuantityOnHand(request.quantityOnHand());
        product.setReorderLevel(request.reorderLevel());
        Product saved = products.save(product);
        if (saved.getQuantityOnHand() > 0) movements.recordSystem(saved, StockMovementType.OPENING_STOCK, saved.getQuantityOnHand(), "Opening stock recorded when product was created", null);
        return ProductResponse.from(saved);
    }

    @Transactional
    public ProductResponse update(UUID id, ProductRequest request) {
        Product product = products.findById(id)
                .filter(Product::isActive)
                .orElseThrow(() -> new NotFoundException("Product not found"));
        String sku = request.sku().trim().toUpperCase();
        products.findBySkuIgnoreCase(sku).filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> { throw new ConflictException("A product with this SKU already exists"); });
        int stockDelta = request.quantityOnHand() - product.getQuantityOnHand();
        product.setSku(sku);
        product.setName(request.name().trim());
        product.setDescription(request.description() == null ? null : request.description().trim());
        product.setUnitPrice(request.unitPrice());
        product.setQuantityOnHand(request.quantityOnHand());
        product.setReorderLevel(request.reorderLevel());
        Product saved = products.save(product);
        if (stockDelta != 0) movements.recordSystem(saved, stockDelta > 0 ? StockMovementType.MANUAL_ADJUSTMENT_INCREASE : StockMovementType.MANUAL_ADJUSTMENT_DECREASE, stockDelta, "Stock quantity changed while editing product details", null);
        return ProductResponse.from(saved);
    }

    @Transactional
    public ProductResponse adjustStock(UUID id, StockAdjustmentRequest request) {
        Product product = products.findLockedById(id).orElseThrow(() -> new NotFoundException("Product not found"));
        product.setQuantityOnHand(product.getQuantityOnHand() + request.quantity());
        movements.recordSystem(product, StockMovementType.RECEIVED, request.quantity(), request.reason() == null || request.reason().isBlank() ? "Stock received" : request.reason(), null);
        return ProductResponse.from(product);
    }
}
