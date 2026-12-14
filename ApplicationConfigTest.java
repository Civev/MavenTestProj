package org.example.Fitness.tests;

import org.example.Fitness.config.ApplicationConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ApplicationConfigTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void shouldLoadDifferentDevAndTestLimits() {
        ApplicationConfig dev = ApplicationConfig.load(
                Path.of("config"),
                "dev",
                null
        );
        ApplicationConfig test = ApplicationConfig.load(
                Path.of("config"),
                "test",
                null
        );

        assertEquals(2, dev.getMaxTrainingParticipants());
        assertEquals(1, dev.getMaxActiveBookingsPerClient());
        assertEquals(4, test.getMaxTrainingParticipants());
        assertEquals(2, test.getMaxActiveBookingsPerClient());
    }

    @Test
    void shouldLoadConfigurationFromExplicitAppConfigPath() throws IOException {
        Path configFile = temporaryDirectory.resolve("dev.properties");
        Files.writeString(
                configFile,
                "max.training.participants=3\n"
                        + "max.active.bookings.per.client=2\n"
        );

        String previousValue = System.getProperty("app.config");
        try {
            System.setProperty("app.config", configFile.toString());
            ApplicationConfig config = ApplicationConfig.load();
            assertEquals("dev", config.getEnvironment());
            assertEquals(3, config.getMaxTrainingParticipants());
            assertEquals(2, config.getMaxActiveBookingsPerClient());
        } finally {
            if (previousValue == null) {
                System.clearProperty("app.config");
            } else {
                System.setProperty("app.config", previousValue);
            }
        }
    }

    @Test
    void shouldRejectZeroLimit() throws IOException {
        Files.writeString(
                temporaryDirectory.resolve("dev.properties"),
                "max.training.participants=0\n"
                        + "max.active.bookings.per.client=1\n"
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> ApplicationConfig.load(
                        temporaryDirectory,
                        "dev",
                        null
                )
        );
        assertTrue(exception.getMessage().contains("больше нуля"));
    }

    @Test
    void shouldRejectMissingRequiredParameter() throws IOException {
        Files.writeString(
                temporaryDirectory.resolve("dev.properties"),
                "max.training.participants=2\n"
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> ApplicationConfig.load(
                        temporaryDirectory,
                        "dev",
                        null
                )
        );
        assertTrue(exception.getMessage().contains(
                "max.active.bookings.per.client"
        ));
    }

    @Test
    void shouldRejectUnknownEnvironment() {
        assertThrows(
                IllegalArgumentException.class,
                () -> ApplicationConfig.load(
                        Path.of("config"),
                        "prod",
                        null
                )
        );
    }
}
