package za.co.harbourops.customer;
import java.time.Instant;
import java.util.UUID;
public record CustomerResponse(UUID id, String name, String email, String phone, Instant createdAt) {
    static CustomerResponse from(Customer c) { return new CustomerResponse(c.getId(), c.getName(), c.getEmail(), c.getPhone(), c.getCreatedAt()); }
}
