package za.co.harbourops.customer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import za.co.harbourops.common.ConflictException;
import za.co.harbourops.common.NotFoundException;
import java.util.List;

@Service
public class CustomerService {
    private final CustomerRepository customers;
    public CustomerService(CustomerRepository customers) { this.customers = customers; }

    @Transactional(readOnly = true)
    public List<CustomerResponse> list() { return customers.findAll().stream().map(CustomerResponse::from).toList(); }

    @Transactional
    public CustomerResponse create(CustomerRequest request) {
        if (customers.findByEmailIgnoreCase(request.email().trim()).isPresent()) {
            throw new ConflictException("A customer with this email already exists");
        }
        Customer customer = new Customer();
        customer.setName(request.name().trim());
        customer.setEmail(request.email().trim().toLowerCase());
        customer.setPhone(request.phone());
        return CustomerResponse.from(customers.save(customer));
    }

    @Transactional
    public CustomerResponse update(java.util.UUID id, CustomerRequest request) {
        Customer customer = customers.findById(id)
                .orElseThrow(() -> new NotFoundException("Customer not found"));
        String email = request.email().trim().toLowerCase();
        customers.findByEmailIgnoreCase(email).filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> { throw new ConflictException("A customer with this email already exists"); });
        customer.setName(request.name().trim());
        customer.setEmail(email);
        customer.setPhone(request.phone() == null ? null : request.phone().trim());
        return CustomerResponse.from(customers.save(customer));
    }
}
