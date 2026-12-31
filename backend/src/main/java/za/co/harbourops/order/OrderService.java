package za.co.harbourops.order;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import za.co.harbourops.common.BadRequestException;
import za.co.harbourops.common.ConflictException;
import za.co.harbourops.common.NotFoundException;
import za.co.harbourops.customer.Customer;
import za.co.harbourops.customer.CustomerRepository;
import za.co.harbourops.product.Product;
import za.co.harbourops.product.ProductRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {
    private final OrderRepository orders;
    private final CustomerRepository customers;
    private final ProductRepository products;
    private final za.co.harbourops.product.StockMovementService movements;

    public OrderService(OrderRepository orders, CustomerRepository customers, ProductRepository products, za.co.harbourops.product.StockMovementService movements) {
        this.orders = orders; this.customers = customers; this.products = products; this.movements = movements;
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> list() {
        return orders.findAllByOrderByCreatedAtDesc().stream().map(OrderResponse::from).toList();
    }

    @Transactional
    public OrderResponse update(UUID id, CreateOrderRequest request) {
        SalesOrder order = orders.findLockedById(id)
                .orElseThrow(() -> new NotFoundException("Order not found"));
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new ConflictException("Only orders awaiting payment can be edited");
        }
        Customer customer = customers.findById(request.customerId())
                .orElseThrow(() -> new NotFoundException("Customer not found"));

        // Release the old reservation before validating and reserving the replacement lines.
        for (OrderItem oldItem : List.copyOf(order.getItems())) {
            Product oldProduct = products.findLockedById(oldItem.getProduct().getId())
                    .orElseThrow(() -> new NotFoundException("Product not found"));
            oldProduct.setQuantityOnHand(oldProduct.getQuantityOnHand() + oldItem.getQuantity());
            movements.recordSystem(oldProduct, za.co.harbourops.product.StockMovementType.ORDER_EDIT_RELEASE, oldItem.getQuantity(), "Previous order reservation released during order edit", order.getOrderNumber());
        }
        order.clearItems();
        order.setCustomer(customer);
        BigDecimal total = BigDecimal.ZERO;
        for (OrderItemRequest line : request.items()) {
            if (line.quantity() <= 0) throw new BadRequestException("Order quantity must be greater than zero");
            Product product = products.findLockedById(line.productId())
                    .orElseThrow(() -> new NotFoundException("Product not found: " + line.productId()));
            if (product.getQuantityOnHand() < line.quantity()) {
                throw new ConflictException("Insufficient stock for " + product.getName());
            }
            product.setQuantityOnHand(product.getQuantityOnHand() - line.quantity());
            movements.recordSystem(product, za.co.harbourops.product.StockMovementType.ORDER_EDIT_RESERVED, -line.quantity(), "Stock reserved for edited order", order.getOrderNumber());
            OrderItem item = new OrderItem();
            item.setProduct(product);
            item.setQuantity(line.quantity());
            item.setUnitPrice(product.getUnitPrice());
            order.addItem(item);
            total = total.add(product.getUnitPrice().multiply(BigDecimal.valueOf(line.quantity())));
        }
        order.setTotalAmount(total);
        return OrderResponse.from(order);
    }

    @Transactional
    public OrderResponse create(CreateOrderRequest request) {
        Customer customer = customers.findById(request.customerId())
                .orElseThrow(() -> new NotFoundException("Customer not found"));
        SalesOrder order = new SalesOrder();
        order.setCustomer(customer);
        order.setOrderNumber("HO-" + LocalDate.now() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        BigDecimal total = BigDecimal.ZERO;

        for (OrderItemRequest line : request.items()) {
            Product product = products.findLockedById(line.productId())
                    .orElseThrow(() -> new NotFoundException("Product not found: " + line.productId()));
            if (line.quantity() <= 0) throw new BadRequestException("Order quantity must be greater than zero");
            if (product.getQuantityOnHand() < line.quantity()) {
                throw new ConflictException("Insufficient stock for " + product.getName());
            }
            product.setQuantityOnHand(product.getQuantityOnHand() - line.quantity());
            movements.recordSystem(product, za.co.harbourops.product.StockMovementType.SALE_RESERVED, -line.quantity(), "Stock reserved for new order", order.getOrderNumber());
            OrderItem item = new OrderItem();
            item.setProduct(product);
            item.setQuantity(line.quantity());
            item.setUnitPrice(product.getUnitPrice());
            order.addItem(item);
            total = total.add(product.getUnitPrice().multiply(BigDecimal.valueOf(line.quantity())));
        }
        order.setTotalAmount(total);
        return OrderResponse.from(orders.save(order));
    }
}
