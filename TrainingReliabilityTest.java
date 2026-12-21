package org.example.Fitness.tests;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.example.Fitness.config.ApplicationConfig;
import org.example.Fitness.models.Client;
import org.example.Fitness.models.Trainer;
import org.example.Fitness.models.Training;
import org.example.Fitness.repository.FitnessRepository;
import org.example.Fitness.services.FailingNotificationService;
import org.example.Fitness.services.MetricsService;
import org.example.Fitness.services.TrainingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class TrainingReliabilityTest {

    private FitnessRepository repository;
    private SimpleMeterRegistry registry;
    private MetricsService metrics;
    private TrainingService service;
    private Trainer trainer;

    @BeforeEach
    void setUp() {
        repository = new FitnessRepository();
        registry = new SimpleMeterRegistry();
        metrics = new MetricsService(registry);
        ApplicationConfig config = ApplicationConfig.load(
                Path.of("config"),
                "test",
                "test-secret"
        );
        service = new TrainingService(repository, metrics, config);
        trainer = new Trainer(
                1,
                "Алексей",
                5,
                new String[]{"Силовые тренировки", "Кардио"}
        );
    }

    @Test
    void shouldRejectEnrollmentWhenTrainingIsFullWithoutChangingState() {
        Training training = createTraining(1, 1);
        Client first = new Client(1, "Первый", "М", 20);
        Client second = new Client(2, "Второй", "М", 21);

        assertTrue(service.enrollClient(1, first));
        int countBeforeFailure = training.Clients.size();

        assertFalse(service.enrollClient(1, second));

        assertEquals(countBeforeFailure, training.Clients.size());
        assertEquals(1.0, registry.get("fitness.training.enrollments.full")
                .counter().count(), 0.001);
        assertEquals(1.0, registry.get("fitness.training.enrollments.failed")
                .tag("reason", "training_full").counter().count(), 0.001);
    }

    @Test
    void shouldRejectDuplicateEnrollmentWithoutChangingState() {
        Training training = createTraining(1, 4);
        Client client = new Client(1, "Клиент", "М", 20);

        assertTrue(service.enrollClient(1, client));
        assertFalse(service.enrollClient(1, client));

        assertEquals(1, training.Clients.size());
        assertEquals(1.0, registry.get("fitness.training.enrollments.failed")
                .tag("reason", "duplicate_or_repository_rejection")
                .counter().count(), 0.001);
    }

    @Test
    void shouldRejectEnrollmentWhenActiveBookingLimitIsReached() {
        createTraining(1, 4);
        createTraining(2, 4);
        createTraining(3, 4);
        Client client = new Client(1, "Клиент", "М", 20);

        assertTrue(service.enrollClient(1, client));
        assertTrue(service.enrollClient(2, client));
        assertFalse(service.enrollClient(3, client));

        assertEquals(0, service.getTraining(3).Clients.size());
        assertEquals(1.0, registry.get("fitness.training.enrollments.failed")
                .tag("reason", "active_booking_limit").counter().count(), 0.001);
    }

    @Test
    void shouldRejectNegativeAndMissingClientParameters() {
        createTraining(1, 4);

        assertFalse(service.enrollClient(1, new Client(-1, "Клиент", "М", 20)));
        assertFalse(service.enrollClient(1, null));
        assertFalse(service.enrollClient(-1, new Client(2, "Клиент", "М", 20)));

        assertEquals(0, service.getTraining(1).Clients.size());
        assertEquals(3.0, registry.get("fitness.application.errors").counter().count(), 0.001);
    }

    @Test
    void shouldEnforceCapacityBoundaryValues() {
        Training training = createTraining(1, 10);

        for (int clientId = 1; clientId <= 4; clientId++) {
            assertTrue(service.enrollClient(
                    1,
                    new Client(clientId, "Клиент " + clientId, "М", 20)
            ));
        }
        assertFalse(service.enrollClient(
                1,
                new Client(5, "Пятый клиент", "М", 20)
        ));

        assertEquals(4, training.Clients.size());
        assertThrows(
                IllegalArgumentException.class,
                () -> service.createTraining(new Training(2, "Нулевая", trainer, 0))
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> service.createTraining(new Training(3, "Отрицательная", trainer, -1))
        );
        assertNull(service.getTraining(2));
        assertNull(service.getTraining(3));
    }

    @Test
    void shouldNotChangeStateWhenTrainingDoesNotExist() {
        assertFalse(service.enrollClient(999, new Client(1, "Клиент", "М", 20)));
        assertTrue(service.getAllTrainings().isEmpty());
        assertEquals(1.0, registry.get("fitness.training.enrollments.failed")
                .tag("reason", "training_not_found").counter().count(), 0.001);
    }

    @Test
    void shouldKeepEnrollmentWhenNotificationDependencyFails() {
        TrainingService serviceWithFailingNotification = new TrainingService(
                repository,
                metrics,
                ApplicationConfig.load(Path.of("config"), "test", "test-secret"),
                new FailingNotificationService()
        );
        Training training = new Training(1, "Силовая", trainer, 4);
        serviceWithFailingNotification.createTraining(training);

        assertTrue(serviceWithFailingNotification.enrollClient(
                1,
                new Client(1, "Клиент", "М", 20)
        ));
        assertEquals(1, training.Clients.size());
        assertEquals(1.0, registry.get("fitness.notifications.errors").counter().count(), 0.001);
        assertEquals(1.0, registry.get("fitness.application.errors").counter().count(), 0.001);

        assertTrue(serviceWithFailingNotification.enrollClient(
                1,
                new Client(2, "Другой клиент", "М", 21)
        ));
        assertEquals(2, training.Clients.size());
    }

    @Test
    void shouldRecoverAndAcceptValidEnrollmentAfterRejectedOperation() {
        Training training = createTraining(1, 1);
        Client first = new Client(1, "Первый", "М", 20);
        Client second = new Client(2, "Второй", "М", 21);

        assertTrue(service.enrollClient(1, first));
        assertFalse(service.enrollClient(1, second));
        assertTrue(service.removeClient(1, first.Id));
        assertTrue(service.enrollClient(1, second));

        assertEquals(1, training.Clients.size());
        assertEquals(second.Id, training.Clients.get(0).Id);
    }

    private Training createTraining(long id, int capacity) {
        Training training = new Training(
                id,
                "Тренировка " + id,
                trainer,
                capacity
        );
        service.createTraining(training);
        return training;
    }
}
