package za.co.harbourops.product;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/inventory/movements")
public class StockMovementController {
    private final StockMovementService service;
    public StockMovementController(StockMovementService service) { this.service = service; }
    @GetMapping public List<StockMovementResponse> list() { return service.list(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasRole('ADMIN')")
    public StockMovementResponse record(@Valid @RequestBody StockMovementRequest request) { return service.record(request); }
}
