package io.github.bandirajesh.servicepulse;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class HeartbeatRegistryTest {
    final Instant start = Instant.parse("2026-01-01T00:00:00Z");
    Clock clock;
    HeartbeatRegistry registry;
    @BeforeEach void setup() {
        clock = mock(Clock.class);
        when(clock.instant()).thenReturn(start);
        registry = new HeartbeatRegistry(clock, 2);
    }
    @Test void expiresExactlyAtDeadlineAndRecovers() {
        var service = registry.register("orders", 30);
        when(clock.instant()).thenReturn(start.plusSeconds(29));
        assertThat(registry.get(service.id()).state()).isEqualTo(HeartbeatRegistry.State.UP);
        when(clock.instant()).thenReturn(start.plusSeconds(30));
        assertThat(registry.incidents()).extracting(HeartbeatRegistry.ServiceView::id).containsExactly(service.id());
        assertThat(registry.heartbeat(service.id()).state()).isEqualTo(HeartbeatRegistry.State.UP);
        assertThat(registry.incidents()).isEmpty();
    }
    @Test void rejectsDuplicateNamesAfterNormalization() {
        registry.register(" orders ", 30);
        assertThatThrownBy(() -> registry.register("ORDERS", 10)).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("409");
    }
    @Test void boundsMemory() {
        registry.register("a", 1); registry.register("b", 1);
        assertThatThrownBy(() -> registry.register("c", 1)).hasMessageContaining("503");
    }
    @Test void deletingAStaleServiceRemovesItsIncidentAndFreesCapacityAndName() {
        var deleted = registry.register("orders", 1);
        var remaining = registry.register("billing", 30);
        when(clock.instant()).thenReturn(start.plusSeconds(1));
        assertThat(registry.incidents()).extracting(HeartbeatRegistry.ServiceView::id).containsExactly(deleted.id());
        assertThatThrownBy(() -> registry.register("shipping", 30)).hasMessageContaining("503");

        registry.delete(deleted.id());

        assertThat(registry.incidents()).isEmpty();
        assertThat(registry.list()).extracting(HeartbeatRegistry.ServiceView::id).containsExactly(remaining.id());
        assertThat(registry.register("ORDERS", 30).id()).isNotEqualTo(deleted.id());
    }
    @Test void rejectsUnknownService() {
        assertThatThrownBy(() -> registry.heartbeat(UUID.randomUUID())).hasMessageContaining("404");
    }
    @Test void returnsSortedSnapshot() {
        registry.register("z", 5); registry.register("a", 5);
        assertThat(registry.list()).extracting(HeartbeatRegistry.ServiceView::name).containsExactly("a", "z");
    }
    @Test void clockCorrectionDoesNotRegressLastSeen() {
        var service = registry.register("a", 10);
        when(clock.instant()).thenReturn(start.minusSeconds(20));
        assertThat(registry.heartbeat(service.id()).lastSeen()).isEqualTo(start);
    }
    @Test void concurrentDuplicateRegistrationCreatesOnlyOneService() throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var attempts = java.util.stream.IntStream.range(0, 20)
                    .mapToObj(i -> executor.submit(() -> {
                        try { registry.register("orders", 30); return true; }
                        catch (ResponseStatusException e) { return false; }
                    })).toList();
            int successes = 0;
            for (var attempt : attempts) if (attempt.get()) successes++;
            assertThat(successes).isEqualTo(1);
            assertThat(registry.list()).hasSize(1);
        }
    }
}
