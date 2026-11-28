package org.example.healthcare.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.LocalDateTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

@TestConfiguration
public class TestClockConfig {

    public static final LocalDateTime MONDAY_7AM = LocalDateTime.of(2031, 1, 6, 7, 0);

    @Bean
    @Primary
    public MutableClock testClock() {
        return new MutableClock(MONDAY_7AM);
    }

    public static class MutableClock extends Clock {

        private Instant instant;
        private final ZoneId zone = ZoneOffset.UTC;

        public MutableClock(LocalDateTime start) {
            set(start);
        }

        public void set(LocalDateTime time) {
            this.instant = time.toInstant(ZoneOffset.UTC);
        }

        public void advance(Duration duration) {
            this.instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(instant, zone);
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
