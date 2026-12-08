package io.github.bandirajesh.servicepulse;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class HeartbeatRegistry {
    public enum State { UP, STALE }
    public record ServiceView(UUID id, String name, int timeoutSeconds, Instant lastSeen, State state) {}
    private record Registration(UUID id, String name, int timeoutSeconds, Instant lastSeen) {}
    private final Map<UUID, Registration> registrations = new LinkedHashMap<>();
    private final Clock clock;
    private final int capacity;

    public HeartbeatRegistry(Clock clock, @Value("${pulse.max-services:1000}") int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("Service capacity must be positive");
        this.clock = clock;
        this.capacity = capacity;
    }

    public synchronized ServiceView register(String rawName, int timeoutSeconds) {
        String name = rawName.strip();
        if (name.isEmpty() || name.length() > 100 || timeoutSeconds < 1 || timeoutSeconds > 86400)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid name or timeout");
        if (registrations.values().stream().anyMatch(r -> r.name().equalsIgnoreCase(name)))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Service name already registered");
        if (registrations.size() >= capacity)
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Registry capacity reached");
        Instant now = clock.instant();
        Registration registration = new Registration(UUID.randomUUID(), name, timeoutSeconds, now);
        registrations.put(registration.id(), registration);
        return view(registration, now);
    }

    public synchronized ServiceView heartbeat(UUID id) {
        Registration old = require(id);
        Instant now = clock.instant();
        // A wall-clock correction must not move lastSeen backwards.
        Instant seen = now.isAfter(old.lastSeen()) ? now : old.lastSeen();
        Registration updated = new Registration(id, old.name(), old.timeoutSeconds(), seen);
        registrations.put(id, updated);
        return view(updated, now);
    }

    public synchronized ServiceView get(UUID id) { return view(require(id), clock.instant()); }

    public synchronized void delete(UUID id) {
        require(id);
        registrations.remove(id);
    }

    public synchronized List<ServiceView> list() {
        Instant now = clock.instant();
        return registrations.values().stream().map(r -> view(r, now))
                .sorted(Comparator.comparing(ServiceView::name)).toList();
    }

    public synchronized List<ServiceView> incidents() {
        return list().stream().filter(s -> s.state() == State.STALE).toList();
    }

    private Registration require(UUID id) {
        Registration registration = registrations.get(id);
        if (registration == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown service");
        return registration;
    }

    private ServiceView view(Registration r, Instant now) {
        State state = now.isBefore(r.lastSeen().plusSeconds(r.timeoutSeconds())) ? State.UP : State.STALE;
        return new ServiceView(r.id(), r.name(), r.timeoutSeconds(), r.lastSeen(), state);
    }
}
