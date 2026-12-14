
package org.example.Fitness.services;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

public class MetricsService {

    private final Counter enrollmentAttempts;
    private final Counter successfulEnrollments;
    private final Counter fullTrainingAttempts;

    public MetricsService(MeterRegistry registry) {

        enrollmentAttempts = Counter.builder("fitness.training.enrollments")
                .description("Total number of training enrollment attempts")
                .register(registry);

        successfulEnrollments = Counter.builder("fitness.training.enrollments.success")
                .description("Number of successful training enrollments")
                .register(registry);

        fullTrainingAttempts = Counter.builder("fitness.training.enrollments.full")
                .description("Number of enrollment attempts when training is full")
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
}
