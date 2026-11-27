package org.example.health;

import lombok.RequiredArgsConstructor;
import org.example.repository.GraphNodeRepository;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Adds a "graphData" entry to /actuator/health:
 * UP with the node count when the dataset is loaded, DOWN if it is empty.
 */
@Component
@RequiredArgsConstructor
public class GraphDataHealthIndicator implements HealthIndicator {

    private final GraphNodeRepository repository;

    @Override
    public Health health() {
        int nodes = repository.count();
        Health.Builder status = nodes > 0 ? Health.up() : Health.down();
        return status.withDetail("nodes", nodes).build();
    }
}
