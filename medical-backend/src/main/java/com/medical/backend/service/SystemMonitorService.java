package com.medical.backend.service;

import com.medical.backend.model.SystemStatus;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class SystemMonitorService {

    private final Sinks.Many<SystemStatus> sink;
    private final AtomicInteger backlog = new AtomicInteger(0);
    private final Random random = new Random();

    public SystemMonitorService() {
        // Multicast sink to allow multiple frontend subscribers
        this.sink = Sinks.many().multicast().onBackpressureBuffer();
    }

    @PostConstruct
    public void init() {
        // Simulate system changes every second
        Flux.interval(Duration.ofSeconds(1))
                .doOnNext(tick -> updateSystemState())
                .subscribe();
    }

    private void updateSystemState() {
        // Simulate backlog changes
        int change = random.nextInt(11) - 5; // -5 to +5
        int currentBacklog = Math.max(0, backlog.addAndGet(change));

        // Simulate occasional spikes
        if (random.nextDouble() > 0.95) {
            currentBacklog = backlog.addAndGet(random.nextInt(50));
        }

        SystemStatus status = new SystemStatus(
                System.currentTimeMillis(),
                currentBacklog,
                random.nextInt(100), // Random active connections
                random.nextDouble() // Random load
        );

        sink.tryEmitNext(status);
    }

    public Flux<SystemStatus> getSystemStatusStream() {
        return sink.asFlux();
    }
}
