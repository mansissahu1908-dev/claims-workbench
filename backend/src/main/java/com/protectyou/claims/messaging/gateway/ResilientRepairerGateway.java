package com.protectyou.claims.messaging.gateway;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * Protects the application from a slow or failing partner:
 * <ul>
 * <li>a time limit on every call,</li>
 * <li>a bounded thread pool, so hung calls cannot pile up,</li>
 * <li>a circuit breaker per partner, so one outage does not affect the others.</li>
 * </ul>
 * Retries stay in the outbox. A real HTTP client must also set connect and read timeouts, because
 * interrupting a thread does not always stop blocking network I/O.
 */
@Primary
@Component
public class ResilientRepairerGateway implements RepairerGateway {

    private final RepairerGateway delegate;
    private final TimeLimiter timeLimiter;
    private final CircuitBreakerRegistry breakers;
    private final ExecutorService calls;
    private final Duration openFor;

    ResilientRepairerGateway(
            @Qualifier("simulatedRepairerGateway") RepairerGateway delegate,
            @Value("${app.gateway.timeout}") Duration timeout,
            @Value("${app.gateway.max-concurrent-calls}") int maxConcurrentCalls,
            @Value("${app.gateway.circuit.window}") int window,
            @Value("${app.gateway.circuit.minimum-calls}") int minimumCalls,
            @Value("${app.gateway.circuit.failure-rate-percent}") float failureRate,
            @Value("${app.gateway.circuit.open-for}") Duration openFor) {
        this.delegate = delegate;
        this.openFor = openFor;
        this.timeLimiter = TimeLimiter.of(TimeLimiterConfig.custom()
                .timeoutDuration(timeout)
                .cancelRunningFuture(true)
                .build());
        this.breakers = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(window)
                .minimumNumberOfCalls(minimumCalls)
                .failureRateThreshold(failureRate)
                .waitDurationInOpenState(openFor)
                .permittedNumberOfCallsInHalfOpenState(1)
                // A full local pool says nothing about the partner.
                .ignoreExceptions(RejectedExecutionException.class)
                .build());
        this.calls = new ThreadPoolExecutor(0, maxConcurrentCalls, 60, TimeUnit.SECONDS, new SynchronousQueue<>());
    }

    @Override
    public void send(long messageId, String to, String body) {
        CircuitBreaker breaker = breakers.circuitBreaker(to);
        try {
            breaker.executeCallable(() -> timeLimiter.executeFutureSupplier(
                    () -> calls.submit(() -> {
                        delegate.send(messageId, to, body);
                        return null;
                    })));
        } catch (CallNotPermittedException e) {
            throw new PartnerUnavailableException("Circuit open for this partner", openFor);
        } catch (RejectedExecutionException e) {
            throw new PartnerUnavailableException("Too many partner calls in progress", openFor);
        } catch (Exception e) {
            throw new IllegalStateException("Partner call failed: " + e.getClass().getSimpleName(), e);
        }
    }

    @PreDestroy
    void shutdown() {
        calls.shutdownNow();
    }
}
