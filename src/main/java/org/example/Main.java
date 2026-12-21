package org.example;
import org.example.Fitness.models.Trainer;
import org.example.Fitness.repository.IFitnessRepository;
import org.example.Fitness.repository.FitnessRepository;
import  org.example.Fitness.services.TrainingService;
import org.example.Fitness.models.Training;
import  org.example.Fitness.models.Client;
import org.example.Fitness.models.Training;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.example.Fitness.services.MetricsService;
import org.example.Fitness.services.PrometheusHttpServer;
import java.io.IOException;
import java.util.jar.Attributes;
import java.util.jar.Manifest;
import java.util.jar.Attributes;
import java.util.jar.Manifest;
import org.example.Fitness.config.ApplicationConfig;
public class Main {

   public static void main(String[] args) throws Exception {
    if (args.length > 0 && "--smoke-test".equals(args[0])) {
        runSmokeTest();
        return;
    }
        Manifest mf = null;
        try {
            mf = new Manifest(
                    Main.class.getResourceAsStream("/META-INF/MANIFEST.MF")
            );
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        Attributes a = mf.getMainAttributes();
        System.out.println("env  = " + a.getValue("App-Env"));
        System.out.println("name = " + a.getValue("App-Name"));
        PrometheusMeterRegistry registry =
                new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);

        MetricsService metricsService = new MetricsService(registry);

        try {
            PrometheusHttpServer metricsServer =
                    new PrometheusHttpServer(registry, 8081);

            metricsServer.start();

        } catch (IOException e) {
            throw new RuntimeException("Failed to start metrics server", e);
        }
        IFitnessRepository repository = new FitnessRepository();

        TrainingService service =
                new TrainingService(repository, metricsService);


        Trainer trainer1 = new Trainer(
                1,
                "Алексей",
                5,
                new String[]{"Силовые тренировки", "Кардио"}
        );

        Trainer trainer2 = new Trainer(
                2,
                "Иван",
                8,
                new String[]{"Йога", "Растяжка"}
        );


        // Создаём клиентов
        Client client1 = new Client(
                1,
                "Трофим",
                "М",
                21
        );

        Client client2 = new Client(
                2,
                "Александр",
                "М",
                23
        );

        Client client3 = new Client(
                3,
                "Анна",
                "Ж",
                22
        );

        Client client4 = new Client(
                4,
                "Мария",
                "Ж",
                25
        );


        // Создаём тренировки
        Training training1 = new Training(
                1,
                "Силовая тренировка",
                trainer1,
                3
        );

        Training training2 = new Training(
                2,
                "Йога",
                trainer2,
                2
        );


        // Добавляем тренировки
        service.createTraining(training1);
        service.createTraining(training2);


        System.out.println("=== Все тренировки ===");

        for (Training training : service.getAllTrainings()) {
            System.out.println(
                    training.Id + ". " +
                            training.Name +
                            " | Тренер: " + training.Trainer.Name +
                            " | Мест: " + training.MaxParticipants
            );
        }


        System.out.println("\n=== Запись клиентов ===");

        boolean result1 = service.enrollClient(1, client1);
        System.out.println(
                "Запись Трофима: " +
                        (result1 ? "успешно" : "отказано")
        );

        boolean result2 = service.enrollClient(1, client2);
        System.out.println(
                "Запись Александра: " +
                        (result2 ? "успешно" : "отказано")
        );

        boolean result3 = service.enrollClient(1, client3);
        System.out.println(
                "Запись Анны: " +
                        (result3 ? "успешно" : "отказано")
        );



        boolean result4 = service.enrollClient(1, client4);

        System.out.println(
                "Запись Марии: " +
                        (result4 ? "успешно" : "отказано — достигнут максимум участников")
        );


        System.out.println("\n=== Участники тренировки ===");

        Training training = service.getTraining(1);

        System.out.println("Тренировка: " + training.Name);
        System.out.println("Тренер: " + training.Trainer.Name);
        System.out.println(
                "Участников: " +
                        training.Clients.size() +
                        "/" +
                        training.MaxParticipants
        );

        for (Client client : training.Clients) {
            System.out.println(
                    "- " + client.Name
            );
        }


        // Проверяем получение конкретной тренировки
        System.out.println("\n=== Поиск тренировки ===");

        Training foundTraining = service.getTraining(2);

        if (foundTraining != null) {
            System.out.println(
                    "Найдена тренировка: " +
                            foundTraining.Name
            );
        }


        System.out.println("\n=== Удаление клиента ===");

        boolean removed = service.removeClient(1, 2);

        System.out.println(
                removed
                        ? "Александр удалён из тренировки"
                        : "Клиент не найден"
        );


        training = service.getTraining(1);

        System.out.println(
                "Участников после удаления: " +
                        training.Clients.size() +
                        "/" +
                        training.MaxParticipants
        );
    }
   private static void runSmokeTest() throws Exception {
        ApplicationConfig config = ApplicationConfig.load();
    
        System.out.println("Environment: " + config.getEnvironment());
        System.out.println("Max training participants: "
                + config.getMaxTrainingParticipants());
        System.out.println("Max active bookings per client: "
                + config.getMaxActiveBookingsPerClient());
    
        java.net.HttpURLConnection connection =
                (java.net.HttpURLConnection)
                        new java.net.URL("http://localhost:8081/metrics")
                                .openConnection();
    
        connection.setConnectTimeout(3000);
        connection.setReadTimeout(3000);
    
        try {
            int status = connection.getResponseCode();
    
            if (status != 200) {
                throw new IllegalStateException(
                        "Prometheus endpoint returned HTTP " + status);
            }
    
            System.out.println("Prometheus endpoint: OK");
            System.out.println("SMOKE_TEST_OK");
        } finally {
            connection.disconnect();
        }
    }
}
