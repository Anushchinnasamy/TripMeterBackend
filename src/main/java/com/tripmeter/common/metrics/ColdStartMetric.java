package com.tripmeter.common.metrics;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.lang.management.ManagementFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Wall-clock time from JVM start to "ready to serve" - the thing that
 * actually matters on Render's free tier, where a sleeping instance costs
 * the rider 30-60s on their first request after idle (see the Deployment
 * section's free-tier reality check). A gauge rather than a timer since
 * this happens exactly once per process lifetime, not something to average
 * across repeated calls.
 */
@Component
public class ColdStartMetric {

    private volatile double startupSeconds = -1;

    public ColdStartMetric(MeterRegistry registry) {
        Gauge.builder("tripmeter.cold_start.duration", this, m -> m.startupSeconds)
                .description("Seconds from JVM start to ApplicationReadyEvent for this process")
                .baseUnit("seconds")
                .register(registry);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        long jvmStartMillis = ManagementFactory.getRuntimeMXBean().getStartTime();
        startupSeconds = (System.currentTimeMillis() - jvmStartMillis) / 1000.0;
    }
}
