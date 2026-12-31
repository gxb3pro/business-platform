
package za.co.harbourops;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import za.co.harbourops.auth.AppUserRepository;
import za.co.harbourops.customer.Customer;
import za.co.harbourops.customer.CustomerRepository;
import za.co.harbourops.order.CreateOrderRequest;
import za.co.harbourops.order.OrderItemRequest;
import za.co.harbourops.order.OrderService;
import za.co.harbourops.product.Product;
import za.co.harbourops.product.ProductRepository;
import za.co.harbourops.product.StockMovementRepository;
import za.co.harbourops.product.StockMovementType;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class HarbourOpsApiIntegrationTest {

    @Container
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:16-alpine")
                    .withDatabaseName("harbourops_test")
                    .withUsername("test")
                    .withPassword("test");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    AppUserRepository users;

    @Autowired
    CustomerRepository customerRepository;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    StockMovementRepository stockMovementRepository;

    @Autowired
    OrderService orderService;

    @Test
    void flywayCreatesSchemaAndBootstrapAdminIsStoredAsAHash() {
        assertThat(users.findByEmailIgnoreCase("admin@harbourops.local"))
                .isPresent();

        assertThat(users.findByEmailIgnoreCase("admin@harbourops.local")
                .orElseThrow().getPasswordHash())
                .startsWith("$2");
    }

    @Test
    void protectedProductEndpointRejectsAnonymousRequests() throws Exception {
        mvc.perform(get("/api/products"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void administratorCanAuthenticateAndCreateAProduct() throws Exception {
        String loginJson = """
                {"email":"admin@harbourops.local","password":"ChangeMe-For-Local-Only!"}
                """;

        String loginBody = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String token = loginBody.replaceFirst(
                ".*\\\"accessToken\\\":\\\"([^\\\"]+)\\\".*",
                "$1"
        );

        assertThat(token)
                .isNotBlank()
                .doesNotContain("accessToken");

        String sku = "TEST-" + System.nanoTime();

        String productJson = """
                {"sku":"%s","name":"Integration Test Coffee","description":"Test fixture","unitPrice":45.50,"quantityOnHand":8,"reorderLevel":2}
                """.formatted(sku);

        mvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson))
                .andExpect(status().isCreated());
    }

    @Test
    @Transactional
    void creatingOrderReservesStockAndRecordsMovement() {

        // Create a test customer
        Customer customer = new Customer();
        customer.setName("Integration Test Customer");
        customer.setEmail(UUID.randomUUID() + "@test.local");

        customerRepository.save(customer);

        // Create a product with 10 units in stock
        Product product = new Product();
        product.setSku("T-" + UUID.randomUUID().toString().substring(0, 20));
        product.setName("Integration Test Product");
        product.setUnitPrice(new BigDecimal("50.00"));
        product.setQuantityOnHand(10);
        product.setReorderLevel(2);

        productRepository.save(product);

        // Create an order for 2 units
        CreateOrderRequest request = new CreateOrderRequest(
                customer.getId(),
                List.of(new OrderItemRequest(product.getId(), 2))
        );

        var orderResponse = orderService.create(request);

        // Confirm that the order was created
        assertThat(orderResponse).isNotNull();

        // Confirm that stock decreased from 10 to 8
        Product updatedProduct = productRepository.findById(product.getId())
                .orElseThrow();

        assertThat(updatedProduct.getQuantityOnHand())
                .isEqualTo(8);

        // Confirm that a SALE_RESERVED movement was recorded
        assertThat(stockMovementRepository.findTop100ByOrderByCreatedAtDesc())
                .anySatisfy(movement -> {
                    assertThat(movement.getProduct().getId())
                            .isEqualTo(product.getId());

                    assertThat(movement.getMovementType())
                            .isEqualTo(StockMovementType.SALE_RESERVED);

                    assertThat(movement.getQuantityDelta())
                            .isEqualTo(-2);
                });
    }
    @Test
    void creatingOrderWithInsufficientStockIsRejected() {

        // Create a test customer
        Customer customer = new Customer();
        customer.setName("Insufficient Stock Test Customer");
        customer.setEmail(UUID.randomUUID() + "@test.local");

        customerRepository.save(customer);

        // Create a product with only 2 units available
        Product product = new Product();
        product.setSku("T-" + UUID.randomUUID().toString().substring(0, 20));
        product.setName("Low Stock Test Product");
        product.setUnitPrice(new BigDecimal("50.00"));
        product.setQuantityOnHand(2);
        product.setReorderLevel(1);

        productRepository.save(product);

        // Attempt to order 3 units
        CreateOrderRequest request = new CreateOrderRequest(
                customer.getId(),
                List.of(new OrderItemRequest(product.getId(), 3))
        );

        // Confirm that the order is rejected
        assertThatThrownBy(() -> orderService.create(request))
                .isInstanceOf(RuntimeException.class);

        // Confirm that stock remains unchanged
        Product unchangedProduct = productRepository.findById(product.getId())
                .orElseThrow();

        assertThat(unchangedProduct.getQuantityOnHand())
                .isEqualTo(2);
    }

    @Test
    @Transactional
    void editingOrderReservesOnlyTheAdditionalStock() {

        // Create a test customer
        Customer customer = new Customer();
        customer.setName("Order Edit Test Customer");
        customer.setEmail(UUID.randomUUID() + "@test.local");

        customerRepository.save(customer);

        // Create a product with 10 units in stock
        Product product = new Product();
        product.setSku("T-" + UUID.randomUUID().toString().substring(0, 20));
        product.setName("Order Edit Test Product");
        product.setUnitPrice(new BigDecimal("50.00"));
        product.setQuantityOnHand(10);
        product.setReorderLevel(2);

        productRepository.save(product);

        // Create an order for 2 units
        CreateOrderRequest initialRequest = new CreateOrderRequest(
                customer.getId(),
                List.of(new OrderItemRequest(product.getId(), 2))
        );

        var createdOrder = orderService.create(initialRequest);

        // Confirm stock decreased from 10 to 8
        Product afterCreation = productRepository.findById(product.getId())
                .orElseThrow();

        assertThat(afterCreation.getQuantityOnHand()).isEqualTo(8);

        // Edit the order from 2 units to 3 units
        CreateOrderRequest updatedRequest = new CreateOrderRequest(
                customer.getId(),
                List.of(new OrderItemRequest(product.getId(), 3))
        );

        var updatedOrder = orderService.update(
                createdOrder.id(),
                updatedRequest
        );

        // Confirm the order was updated
        assertThat(updatedOrder).isNotNull();
        assertThat(updatedOrder.id()).isEqualTo(createdOrder.id());

        // Confirm only one additional unit was deducted
        Product afterUpdate = productRepository.findById(product.getId())
                .orElseThrow();

        assertThat(afterUpdate.getQuantityOnHand()).isEqualTo(7);
    }

}
