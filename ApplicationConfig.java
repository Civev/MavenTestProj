package org.example.Fitness.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Загружает и проверяет внешнюю конфигурацию приложения.
 */
public final class ApplicationConfig {

    private static final Logger logger =
            LoggerFactory.getLogger(ApplicationConfig.class);

    private final String environment;
    private final int maxTrainingParticipants;
    private final int maxActiveBookingsPerClient;
    private final String adminCancelSecret;

    private ApplicationConfig(
            String environment,
            int maxTrainingParticipants,
            int maxActiveBookingsPerClient,
            String adminCancelSecret
    ) {
        this.environment = environment;
        this.maxTrainingParticipants = maxTrainingParticipants;
        this.maxActiveBookingsPerClient = maxActiveBookingsPerClient;
        this.adminCancelSecret = adminCancelSecret;
    }

    /**
     * Загружает конфигурацию из файла, указанного через -Dapp.config.
     * Если свойство не задано, поддерживается выбор через APP_ENV.
     */
    public static ApplicationConfig load() {
        String explicitConfig = System.getProperty("app.config");
        if (explicitConfig != null && !explicitConfig.isBlank()) {
            Path configFile = Path.of(explicitConfig);
            String fileName = configFile.getFileName().toString();
            String environment;
            if ("dev.properties".equals(fileName)) {
                environment = "dev";
            } else if ("test.properties".equals(fileName)) {
                environment = "test";
            } else {
                logger.error("Некорректное имя файла конфигурации: {}", configFile);
                throw new IllegalArgumentException(
                        "Имя файла app.config должно быть dev.properties или test.properties: "
                                + configFile
                );
            }
            return loadFile(
                    configFile,
                    environment,
                    System.getenv("ADMIN_CANCEL_SECRET")
            );
        }

        String environment = System.getProperty("app.env");
        if (environment == null || environment.isBlank()) {
            environment = System.getenv("APP_ENV");
        }
        if (environment == null || environment.isBlank()) {
            logger.error("Не задано окружение приложения");
            throw new IllegalStateException(
                    "Не задано окружение. Используйте -Dapp.config=<путь> "
                            + "или APP_ENV=dev/test."
            );
        }

        String configDirectory = System.getProperty("app.config.dir", "config");
        return load(
                Path.of(configDirectory),
                environment,
                System.getenv("ADMIN_CANCEL_SECRET")
        );
    }

    public static ApplicationConfig load(
            Path configDirectory,
            String environment,
            String adminCancelSecret
    ) {
        validateEnvironment(environment);
        Path configFile = configDirectory.resolve(environment + ".properties");
        return loadFile(configFile, environment, adminCancelSecret);
    }

    private static ApplicationConfig loadFile(
            Path configFile,
            String environment,
            String adminCancelSecret
    ) {
        validateEnvironment(environment);
        Properties properties = new Properties();

        try (InputStream input = Files.newInputStream(configFile)) {
            properties.load(input);
        } catch (IOException exception) {
            logger.error("Не удалось загрузить конфигурацию: {}", configFile, exception);
            throw new IllegalStateException(
                    "Не удалось загрузить конфигурацию: " + configFile,
                    exception
            );
        }

        int maxParticipants = readPositiveInteger(
                properties,
                "max.training.participants",
                configFile
        );
        int maxBookings = readPositiveInteger(
                properties,
                "max.active.bookings.per.client",
                configFile
        );

        return new ApplicationConfig(
                environment,
                maxParticipants,
                maxBookings,
                adminCancelSecret
        );
    }

    private static void validateEnvironment(String environment) {
        if (!"dev".equals(environment) && !"test".equals(environment)) {
            logger.warn("Отклонено неизвестное окружение: {}", environment);
            throw new IllegalArgumentException(
                    "Неизвестное окружение '" + environment
                            + "'. Допустимые значения: dev, test."
            );
        }
    }

    private static int readPositiveInteger(
            Properties properties,
            String key,
            Path configFile
    ) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            logger.error("В конфигурации {} отсутствует параметр {}", configFile, key);
            throw new IllegalArgumentException(
                    "В файле " + configFile
                            + " отсутствует обязательный параметр " + key
            );
        }

        try {
            int parsed = Integer.parseInt(value.trim());
            if (parsed <= 0) {
                logger.error("Параметр {} должен быть больше нуля: {}", key, value);
                throw new IllegalArgumentException(
                        "Параметр " + key + " должен быть больше нуля: " + value
                );
            }
            return parsed;
        } catch (NumberFormatException exception) {
            logger.error("Параметр {} должен быть целым числом: {}", key, value);
            throw new IllegalArgumentException(
                    "Параметр " + key + " должен быть целым числом: " + value,
                    exception
            );
        }
    }

    public String getEnvironment() {
        return environment;
    }

    public int getMaxTrainingParticipants() {
        return maxTrainingParticipants;
    }

    public int getMaxActiveBookingsPerClient() {
        return maxActiveBookingsPerClient;
    }

    public boolean isAdminSecretValid(String suppliedSecret) {
        if (adminCancelSecret == null || adminCancelSecret.isBlank()
                || suppliedSecret == null || suppliedSecret.isBlank()) {
            return false;
        }

        return MessageDigest.isEqual(
                adminCancelSecret.getBytes(StandardCharsets.UTF_8),
                suppliedSecret.getBytes(StandardCharsets.UTF_8)
        );
    }
}
