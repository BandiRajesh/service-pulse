package io.github.bandirajesh.servicepulse;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class ServiceController {
    public record RegisterRequest(@NotBlank @Size(max = 100) String name,
                                  @Min(1) @Max(86400) int timeoutSeconds) {}
    private final HeartbeatRegistry registry;
    public ServiceController(HeartbeatRegistry registry) { this.registry = registry; }

    @PostMapping("/services")
    public ResponseEntity<HeartbeatRegistry.ServiceView> register(@Valid @RequestBody RegisterRequest request) {
        var service = registry.register(request.name(), request.timeoutSeconds());
        return ResponseEntity.created(URI.create("/api/v1/services/" + service.id())).body(service);
    }
    @GetMapping("/services") public List<HeartbeatRegistry.ServiceView> list() { return registry.list(); }
    @GetMapping("/services/{id}") public HeartbeatRegistry.ServiceView get(@PathVariable UUID id) { return registry.get(id); }
    @DeleteMapping("/services/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        registry.delete(id);
    }

    @PostMapping("/services/{id}/heartbeats")
    public HeartbeatRegistry.ServiceView heartbeat(@PathVariable UUID id) { return registry.heartbeat(id); }
    @GetMapping("/incidents") public List<HeartbeatRegistry.ServiceView> incidents() { return registry.incidents(); }
}
