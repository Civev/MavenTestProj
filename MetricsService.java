package org.example.Fitness.services;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

public class MetricsService {

    private final MeterRegistry registry;
    private final Counter enrollmentAttempts;
    private final Counter successfulEnrollments;
    private final Counter fullTrainingAttempts;
    private final Counter applicationErrors;
    private final Counter notificationErrors;

    public MetricsService(MeterRegistry registry) {
        this.registry = registry;
        enrollmentAttempts = Counter.builder("fitness.training.enrollments")
                .description("Total number of training enrollment attempts")
                .register(registry);
        successfulEnrollments = Counter.builder(
                        "fitness.training.enrollments.success"
                )
                .description("Number of successful training enrollments")
                .register(registry);
        fullTrainingAttempts = Counter.builder(
                        "fitness.training.enrollments.full"
                )
                .description("Number of enrollment attempts when training is full")
                .register(registry);
        applicationErrors = Counter.builder("fitness.application.errors")
                .description("Total number of handled application errors")
                .register(registry);
        notificationErrors = Counter.builder("fitness.notifications.errors")
                .description("Total number of notification delivery errors")
                .register(registry);
    }

    public void recordEnrollmentAttempt() {
        enrollmentAttempts.increment();
    }

    public void recordSuccessfulEnrollment() {
        successfulEnrollments.increment();
    }

    public void recordFullTraining() {
        fullTrainingAttempts.increment();
    }

    public void recordFailedEnrollment(String reason) {
        registry.counter(
                "fitness.training.enrollments.failed",
                "reason",
                reason
        ).increment();
        applicationErrors.increment();
    }

    public void recordNotificationFailure() {
        notificationErrors.increment();
        applicationErrors.increment();
    }

    public void recordApplicationError() {
        applicationErrors.increment();
    }
}
