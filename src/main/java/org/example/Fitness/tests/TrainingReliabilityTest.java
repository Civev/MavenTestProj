
package org.example.Fitness.tests;

import org.example.Fitness.models.Client;
import org.example.Fitness.models.Trainer;
import org.example.Fitness.models.Training;
import org.example.Fitness.repository.IFitnessRepository;
import org.example.Fitness.services.MetricsService;
import org.example.Fitness.services.TrainingService;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class TrainingReliabilityTest {

    private SimpleMeterRegistry registry;
    private MetricsService metrics;
    private TestRepository repository;
    private TrainingService service;

    private Trainer trainer;
    private Client client;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        metrics = new MetricsService(registry);
        repository = new TestRepository();
        service = new TrainingService(repository, metrics);

        trainer = new Trainer(
                1,
                "Алексей",
                5,
                new String[]{"Силовые тренировки"}
        );

        client = new Client(1, "Трофим", "М", 21);
    }

    @Test
    void shouldRejectEnrollmentWhenCapacityIsZero() {
        Training training = new Training(
                1, "Тренировка", trainer, 0
        );

        service.createTraining(training);

        assertFalse(service.enrollClient(1, client));
        assertTrue(training.Clients.isEmpty());
    }

    @Test
    void shouldRejectEnrollmentWhenCapacityIsNegative() {
        Training training = new Training(
                1, "Тренировка", trainer, -1
        );

        service.createTraining(training);

        assertFalse(service.enrollClient(1, client));
        assertTrue(training.Clients.isEmpty());
    }

    @Test
    void shouldNotChangeParticipantsAfterFailedEnrollment() {
        Training training = new Training(
                1, "Тренировка", trainer, 1
        );

        service.createTraining(training);

        Client firstClient = new Client(1, "Трофим", "М", 21);
        Client secondClient = new Client(2, "Анна", "Ж", 22);

        assertTrue(service.enrollClient(1, firstClient));
        assertFalse(service.enrollClient(1, secondClient));

        assertEquals(1, training.Clients.size());
        assertEquals(firstClient, training.Clients.get(0));
    }

    @Test
    void shouldPropagateRepositoryException() {
        Training training = new Training(
                1, "Тренировка", trainer, 5
        );

        service.createTraining(training);
        repository.failOnAdd = true;

        assertThrows(
                IllegalStateException.class,
                () -> service.enrollClient(1, client)
        );

        assertTrue(training.Clients.isEmpty());
    }

    @Test
    void shouldRecordEnrollmentMetricsCorrectly() {
        Training training = new Training(
                1, "Тренировка", trainer, 1
        );

        service.createTraining(training);

        Client secondClient = new Client(2, "Анна", "Ж", 22);

        service.enrollClient(1, client);
        service.enrollClient(1, secondClient);

        assertEquals(
                2.0,
                registry.get("fitness.training.enrollments")
                        .counter().count()
        );

        assertEquals(
                1.0,
                registry.get("fitness.training.enrollments.success")
                        .counter().count()
        );

        assertEquals(
                1.0,
                registry.get("fitness.training.enrollments.full")
                        .counter().count()
        );
    }

    @Test
    void shouldCountAttemptForMissingTraining() {
        assertFalse(service.enrollClient(999, client));

        assertEquals(
                1.0,
                registry.get("fitness.training.enrollments")
                        .counter().count()
        );

        assertEquals(
                0.0,
                registry.get("fitness.training.enrollments.success")
                        .counter().count()
        );
    }

    private static class TestRepository implements IFitnessRepository {

        private final Map<Long, Training> trainings = new HashMap<>();
        private boolean failOnAdd;

        @Override
        public void addTraining(Training training) {
            trainings.put(training.Id, training);
        }

        @Override
        public Training getTraining(long id) {
            return trainings.get(id);
        }

        @Override
        public List<Training> getAllTrainings() {
            return new ArrayList<>(trainings.values());
        }

        @Override
        public boolean addClientToTraining(long trainingId, Client client) {
            if (failOnAdd) {
                throw new IllegalStateException("Repository failure");
            }

            Training training = trainings.get(trainingId);

            if (training == null
                    || training.Clients.size() >= training.MaxParticipants) {
                return false;
            }

            boolean alreadyEnrolled = training.Clients.stream()
                    .anyMatch(existing -> existing.Id == client.Id);

            if (alreadyEnrolled) {
                return false;
            }

            training.Clients.add(client);
            return true;
        }

        @Override
        public boolean removeClientFromTraining(
                long trainingId,
                long clientId
        ) {
            Training training = trainings.get(trainingId);

            if (training == null) {
                return false;
            }

            return training.Clients.removeIf(
                    existing -> existing.Id == clientId
            );
        }
    }
}
