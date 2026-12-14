package org.example;

import org.example.Fitness.config.ApplicationConfig;
import org.example.Fitness.models.Client;
import org.example.Fitness.models.Trainer;
import org.example.Fitness.models.Training;
import org.example.Fitness.repository.FitnessRepository;
import org.example.Fitness.repository.IFitnessRepository;
import org.example.Fitness.services.MetricsService;
import org.example.Fitness.services.PrometheusHttpServer;
import org.example.Fitness.services.TrainingService;

import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;

import java.io.IOException;

/**
 * Демонстрационное приложение фитнес-центра.
 */
public class Main {

    private static final int METRICS_PORT = 8081;

    private Main() {
    }

    public static void main(String[] args) {
        boolean smokeTest = containsArgument(args, "--smoke-test")
                || containsArgument(args, "--demo-only");
        ApplicationConfig config = ApplicationConfig.load();
        String adminSecret = System.getenv("ADMIN_CANCEL_SECRET");

        printConfiguration(config);

        PrometheusMeterRegistry registry =
                new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        runDemoScenario(config, new MetricsService(registry), adminSecret, smokeTest);

        if (!smokeTest) {
            startMetricsServer(registry);
        } else {
            System.out.println("SMOKE_TEST_OK");
        }
    }

    private static void printConfiguration(ApplicationConfig config) {
        System.out.println("Окружение: " + config.getEnvironment());
        System.out.println(
                "Максимум участников тренировки: "
                        + config.getMaxTrainingParticipants()
        );
        System.out.println(
                "Максимум активных записей клиента: "
                        + config.getMaxActiveBookingsPerClient()
        );
    }

    private static void runDemoScenario(
            ApplicationConfig config,
            MetricsService metrics,
            String adminSecret,
            boolean smokeTest
    ) {
        IFitnessRepository repository = new FitnessRepository();
        TrainingService service = new TrainingService(repository, metrics, config);
        Trainer trainer = new Trainer(
                1,
                "Алексей",
                5,
                new String[]{"Силовые тренировки", "Кардио"}
        );

        verifyTrainingParticipantLimit(service, trainer, config);
        verifyActiveBookingLimit(service, trainer, config);
        verifyAdministrativeCancellation(
                service,
                trainer,
                adminSecret,
                smokeTest
        );
    }

    private static void verifyTrainingParticipantLimit(
            TrainingService service,
            Trainer trainer,
            ApplicationConfig config
    ) {
        int limit = config.getMaxTrainingParticipants();
        Training training = new Training(
                1,
                "Проверка вместимости",
                trainer,
                limit + 5
        );
        service.createTraining(training);

        System.out.println("\n=== Проверка лимита участников ===");
        for (int index = 0; index < limit; index++) {
            Client client = new Client(
                    index + 1,
                    "Клиент " + (index + 1),
                    "М",
                    20 + index
            );
            if (!service.enrollClient(training.Id, client)) {
                throw new IllegalStateException(
                        "Не удалось записать клиента до достижения лимита участников."
                );
            }
        }

        boolean extraEnrollment = service.enrollClient(
                training.Id,
                new Client(1000, "Сверх лимита", "М", 30)
        );
        if (extraEnrollment || training.Clients.size() != limit) {
            throw new IllegalStateException(
                    "Проверка максимального количества "
                            + "участников завершилась ошибкой."
            );
        }
        System.out.println(
                "Успешно записано: " + training.Clients.size()
                        + "; следующая запись отклонена."
        );
    }

    private static void verifyActiveBookingLimit(
            TrainingService service,
            Trainer trainer,
            ApplicationConfig config
    ) {
        int limit = config.getMaxActiveBookingsPerClient();
        Client client = new Client(2000, "Клиент с лимитом записей", "М", 25);

        System.out.println("\n=== Проверка лимита активных записей ===");
        for (int index = 0; index < limit; index++) {
            long trainingId = 10L + index;
            service.createTraining(new Training(
                    trainingId,
                    "Тренировка " + (index + 1),
                    trainer,
                    config.getMaxTrainingParticipants() + 1
            ));
            if (!service.enrollClient(trainingId, client)) {
                throw new IllegalStateException(
                        "Не удалось записать клиента до достижения "
                                + "лимита активных записей."
                );
            }
        }

        long extraTrainingId = 10L + limit;
        service.createTraining(new Training(
                extraTrainingId,
                "Дополнительная тренировка",
                trainer,
                config.getMaxTrainingParticipants() + 1
        ));
        boolean extraBooking = service.enrollClient(extraTrainingId, client);
        if (extraBooking) {
            throw new IllegalStateException(
                    "Приложение разрешило превысить лимит активных записей клиента."
            );
        }
        System.out.println(
                "Активных записей: " + limit
                        + "; следующая запись отклонена."
        );
    }

    private static void verifyAdministrativeCancellation(
            TrainingService service,
            Trainer trainer,
            String adminSecret,
            boolean smokeTest
    ) {
        System.out.println("\n=== Проверка административной отмены ===");
        if (adminSecret == null || adminSecret.isBlank()) {
            if (smokeTest) {
                throw new IllegalStateException(
                        "Не передан ADMIN_CANCEL_SECRET из Jenkins Credentials."
                );
            }
            System.out.println("Секрет не задан; административная отмена пропущена.");
            return;
        }

        long trainingId = 100;
        Client client = new Client(3000, "Клиент для отмены", "М", 28);
        service.createTraining(new Training(
                trainingId,
                "Административная проверка",
                trainer,
                2
        ));
        if (!service.enrollClient(trainingId, client)) {
            throw new IllegalStateException(
                    "Не удалось создать запись для проверки административной отмены."
            );
        }

        if (!service.cancelEnrollmentAsAdmin(trainingId, client.Id, adminSecret)) {
            throw new IllegalStateException(
                    "Административная отмена записи не прошла проверку секрета."
            );
        }
        System.out.println("Административная отмена подтверждена.");
    }

    private static void startMetricsServer(PrometheusMeterRegistry registry) {
        try {
            PrometheusHttpServer metricsServer =
                    new PrometheusHttpServer(registry, METRICS_PORT);
            metricsServer.start();
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Не удалось запустить HTTP-сервер метрик на порту "
                            + METRICS_PORT,
                    exception
            );
        }
    }

    private static boolean containsArgument(String[] args, String expected) {
        for (String arg : args) {
            if (expected.equals(arg)) {
                return true;
            }
        }
        return false;
    }
}
