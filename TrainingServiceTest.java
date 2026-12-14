package org.example.Fitness.tests;

import org.example.Fitness.config.ApplicationConfig;
import org.example.Fitness.models.Client;
import org.example.Fitness.models.Trainer;
import org.example.Fitness.models.Training;
import org.example.Fitness.repository.FitnessRepository;
import org.example.Fitness.repository.IFitnessRepository;
import org.example.Fitness.services.TrainingService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

public class TrainingServiceTest {

    private TrainingService service;
    private Trainer trainer;
    private Client client1;
    private Client client2;
    private Client client3;
    private Client client4;

    @BeforeEach
    void setUp() {
        IFitnessRepository repository = new FitnessRepository();
        ApplicationConfig config =
                ApplicationConfig.load(Path.of("config"), "test", "test-secret");
        service = new TrainingService(repository, config);

        trainer = new Trainer(
                1,
                "Алексей",
                5,
                new String[]{"Силовые тренировки", "Кардио"}
        );

        client1 = new Client(1, "Трофим", "М", 21);
        client2 = new Client(2, "Александр", "М", 23);
        client3 = new Client(3, "Анна", "Ж", 22);
        client4 = new Client(4, "Мария", "Ж", 25);
    }

    @Test
    void shouldEnrollClient() {
        Training training = new Training(
                1,
                "Силовая тренировка",
                trainer,
                3
        );
        service.createTraining(training);

        boolean result = service.enrollClient(1, client1);

        assertTrue(result);
        assertEquals(1, training.Clients.size());
        assertEquals(client1, training.Clients.get(0));
    }

    @Test
    void shouldRejectEnrollmentToMissingTraining() {
        assertFalse(service.enrollClient(9999, client1));
    }

    @Test
    void shouldNotEnrollSameClientTwice() {
        service.createTraining(new Training(
                1,
                "Силовая тренировка",
                trainer,
                3
        ));

        assertTrue(service.enrollClient(1, client1));
        assertFalse(service.enrollClient(1, client1));
        assertEquals(1, service.getTraining(1).Clients.size());
    }

    @Test
    void shouldNotEnrollWhenTrainingIsFull() {
        Training training = new Training(
                1,
                "Силовая тренировка",
                trainer,
                3
        );
        service.createTraining(training);

        assertTrue(service.enrollClient(1, client1));
        assertTrue(service.enrollClient(1, client2));
        assertTrue(service.enrollClient(1, client3));
        assertFalse(service.enrollClient(1, client4));
        assertEquals(3, training.Clients.size());
    }

    @Test
    void shouldEnforceMaximumActiveBookingsPerClient() {
        service.createTraining(new Training(1, "Силовая", trainer, 4));
        service.createTraining(new Training(2, "Йога", trainer, 4));
        service.createTraining(new Training(3, "Кардио", trainer, 4));

        assertTrue(service.enrollClient(1, client1));
        assertTrue(service.enrollClient(2, client1));
        assertFalse(service.enrollClient(3, client1));
    }

    @Test
    void shouldRequireSecretForAdministrativeCancellation() {
        service.createTraining(new Training(1, "Силовая", trainer, 4));
        assertTrue(service.enrollClient(1, client1));

        assertFalse(service.cancelEnrollmentAsAdmin(1, client1.Id, "wrong-secret"));
        assertEquals(1, service.getTraining(1).Clients.size());

        assertTrue(service.cancelEnrollmentAsAdmin(1, client1.Id, "test-secret"));
        assertEquals(0, service.getTraining(1).Clients.size());
    }
}
