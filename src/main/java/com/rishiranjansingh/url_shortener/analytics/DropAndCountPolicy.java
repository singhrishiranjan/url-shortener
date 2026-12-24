package com.rishiranjansingh.url_shortener.analytics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadPoolExecutor;


// Click analytics are best-effort. When the queue is full we drop the click and count the drop, rather than
// making the redirect wait (CallerRunsPolicy) or fail (AbortPolicy).
public class DropAndCountPolicy implements RejectedExecutionHandler {
    private static final Logger log = LoggerFactory.getLogger(DropAndCountPolicy.class);

    private final Counter dropped;

    public DropAndCountPolicy(MeterRegistry registry) {
        this.dropped = Counter.builder("clicks.dropped")
            .description("Click events dropped because the analytics queue was full")
            .register(registry);
    }

    @Override
    public void rejectedExecution(Runnable task, ThreadPoolExecutor executor) {
        dropped.increment();
        log.warn("Click analytics queue is full: dropping a click event");
    }
}
