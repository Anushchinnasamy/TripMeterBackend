package com.tripmeter.common.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import org.springframework.stereotype.Component;

/**
 * The small set of domain-specific signals this project's own free-tier
 * constraints make worth watching, on top of whatever Actuator/Micrometer
 * expose for free (JVM, HTTP, datasource pool). Each one answers a question
 * generic metrics can't: is the offline-sync outbox backing up, is mileage
 * silently going un-computed for riders with real fill-up history, is a
 * city's benchmark cohort chronically too thin to ever surface. One
 * component rather than scattering {@code MeterRegistry} calls inline,
 * so every metric name lives in exactly one place.
 */
@Component
public class TripMeterMetrics {

    private final DistributionSummary syncBatchSize;
    private final Timer outboxLag;
    private final Counter outboxDeadLettered;
    private final Counter mileageComputationFailures;
    private final Counter benchmarkCohortRejections;

    public TripMeterMetrics(MeterRegistry registry) {
        this.syncBatchSize = DistributionSummary.builder("tripmeter.sync.batch.size")
                .description("Number of operations in each offline-sync batch request")
                .register(registry);
        this.outboxLag = Timer.builder("tripmeter.outbox.lag")
                .description("Time between an outbox row being created and this job processing it")
                .register(registry);
        this.outboxDeadLettered = Counter.builder("tripmeter.outbox.dead_lettered")
                .description("Outbox rows dead-lettered after exhausting their retry attempts")
                .register(registry);
        this.mileageComputationFailures = Counter.builder("tripmeter.mileage.computation_failures")
                .description("Mileage/efficiency requests that came back INSUFFICIENT_DATA")
                .register(registry);
        this.benchmarkCohortRejections = Counter.builder("tripmeter.benchmark.cohort_rejections")
                .description("Benchmark requests rejected for not meeting the k-anonymity floor")
                .register(registry);
    }

    public void recordSyncBatchSize(int size) {
        syncBatchSize.record(size);
    }

    public void recordOutboxLag(Duration lag) {
        outboxLag.record(lag);
    }

    public void incrementOutboxDeadLettered() {
        outboxDeadLettered.increment();
    }

    public void incrementMileageComputationFailure() {
        mileageComputationFailures.increment();
    }

    public void incrementBenchmarkCohortRejection() {
        benchmarkCohortRejections.increment();
    }
}
