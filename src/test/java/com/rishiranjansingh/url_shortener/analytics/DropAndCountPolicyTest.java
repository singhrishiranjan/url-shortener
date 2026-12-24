package com.rishiranjansingh.url_shortener.analytics;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class DropAndCountPolicyTest {
    @Test
    void everyRejectedTaskIsDroppedWithoutRunningAndCounted() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        DropAndCountPolicy policy = new DropAndCountPolicy(registry);
        boolean[] ran = {false};

        policy.rejectedExecution(() -> ran[0] = true, null);
        policy.rejectedExecution(() -> ran[0] = true, null);

        assertThat(ran[0]).isFalse();
        assertThat(registry.get("clicks.dropped").counter().count()).isEqualTo(2.0);
    }
}
