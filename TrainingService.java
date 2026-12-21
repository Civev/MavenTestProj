package org.example.Fitness.services;

import org.example.Fitness.config.ApplicationConfig;
import org.example.Fitness.models.Client;
import org.example.Fitness.models.Training;
import org.example.Fitness.repository.IFitnessRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import java.util.List;

public class TrainingService {

    private static final Logger logger =
            LoggerFactory.getLogger(TrainingService.class);

    private final IFitnessRepository repository;
    private final MetricsService metrics;
    private final ApplicationConfig config;
    private final NotificationService notificationService;

    public TrainingService(
            IFitnessRepository repository,
            ApplicationConfig config
    ) {
        this(
                repository,
                new MetricsService(new SimpleMeterRegistry()),
                config,
                new ConsoleNotificationService()
        );
    }

    public TrainingService(
            IFitnessRepository repository,
            MetricsService metrics,
            ApplicationConfig config
    ) {
        this(
                repository,
                metrics,
                config,
                new ConsoleNotificationService()
        );
    }

    public TrainingService(
            IFitnessRepository repository,
            MetricsService metrics,
            ApplicationConfig config,
            NotificationService notificationService
    ) {
        this.repository = repository;
        this.metrics = metrics;
        this.config = config;
        this.notificationService = notificationService;
    }

    public void createTraining(Training training) {
        logger.info("Training creation started");
        if (training == null) {
            metrics.recordApplicationError();
            logger.error("Training creation rejected: training is null");
            throw new IllegalArgumentException("Training must not be null");
        }
        if (training.Id <= 0) {
            metrics.recordApplicationError();
            logger.warn("Training creation rejected: invalid training id {}", training.Id);
            throw new IllegalArgumentException("Training id must be positive");
        }
        if (training.Name == null || training.Name.isBlank()) {
            metrics.recordApplicationError();
            logger.warn("Training creation rejected: empty training name");
            throw new IllegalArgumentException("Training name must not be empty");
        }
        if (training.MaxParticipants <= 0) {
            metrics.recordApplicationError();
            logger.warn(
                    "Training creation rejected: invalid participant capacity {}",
                    training.MaxParticipants
            );
            throw new IllegalArgumentException(
                    "Training participant capacity must be positive"
            );
        }
        if (repository.getTraining(training.Id) != null) {
            metrics.recordApplicationError();
            logger.warn("Training creation rejected: duplicate training id {}", training.Id);
            throw new IllegalArgumentException("Training id already exists");
        }
        repository.addTraining(training);
        logger.info("Training {} created successfully", training.Id);
    }

    public Training getTraining(long id) {
        return repository.getTraining(id);
    }

    public List<Training> getAllTrainings() {
        return repository.getAllTrainings();
    }

    public boolean enrollClient(long trainingId, Client client) {
        logger.info("Enrollment started for training {}", trainingId);
        metrics.recordEnrollmentAttempt();

        if (trainingId <= 0) {
            logger.warn("Enrollment rejected: invalid training id {}", trainingId);
            metrics.recordFailedEnrollment("invalid_training_id");
            return false;
        }
        if (client == null || client.Id <= 0
                || client.Name == null || client.Name.isBlank()) {
            logger.warn("Enrollment rejected: invalid client data");
            metrics.recordFailedEnrollment("invalid_client");
            return false;
        }

        Training training = repository.getTraining(trainingId);
        if (training == null) {
            logger.warn(
                    "Cannot enroll client {}: training {} not found",
                    client.Id,
                    trainingId
            );
            metrics.recordFailedEnrollment("training_not_found");
            return false;
        }

        int trainingLimit = Math.min(
                training.MaxParticipants,
                config.getMaxTrainingParticipants()
        );

        if (training.Clients.size() >= trainingLimit) {
            metrics.recordFullTraining();
            metrics.recordFailedEnrollment("training_full");
            logger.warn(
                    "Cannot enroll client {}: training {} reached participant limit {}",
                    client.Id,
                    trainingId,
                    trainingLimit
            );
            return false;
        }

        long activeBookings = repository.getAllTrainings().stream()
                .flatMap(item -> item.Clients.stream())
                .filter(item -> item.Id == client.Id)
                .count();

        if (activeBookings >= config.getMaxActiveBookingsPerClient()) {
            logger.warn(
                    "Cannot enroll client {}: active booking limit {} reached",
                    client.Id,
                    config.getMaxActiveBookingsPerClient()
            );
            metrics.recordFailedEnrollment("active_booking_limit");
            return false;
        }

        boolean result = repository.addClientToTraining(trainingId, client);
        if (!result) {
            logger.warn(
                    "Enrollment rejected for client {} in training {}",
                    client.Id,
                    trainingId
            );
            metrics.recordFailedEnrollment("duplicate_or_repository_rejection");
            return false;
        }

        metrics.recordSuccessfulEnrollment();
        logger.info(
                "Client {} successfully enrolled in training {}",
                client.Id,
                trainingId
        );
        try {
            notificationService.sendNotification(
                    "Client " + client.Id + " enrolled in training " + trainingId
            );
        } catch (IllegalStateException exception) {
            metrics.recordNotificationFailure();
            logger.error(
                    "Enrollment notification failed for client {} and training {}: {}",
                    client.Id,
                    trainingId,
                    exception.getMessage()
            );
        }
        return true;
    }

    public boolean removeClient(long trainingId, long clientId) {
        return repository.removeClientFromTraining(trainingId, clientId);
    }

    public boolean cancelEnrollmentAsAdmin(
            long trainingId,
            long clientId,
            String suppliedSecret
    ) {
        if (!config.isAdminSecretValid(suppliedSecret)) {
            logger.warn(
                    "Administrative cancellation rejected: invalid or missing secret"
            );
            metrics.recordFailedEnrollment("invalid_admin_secret");
            return false;
        }

        boolean cancelled =
                repository.removeClientFromTraining(trainingId, clientId);
        if (cancelled) {
            logger.info(
                    "Administrative cancellation completed for training {} and client {}",
                    trainingId,
                    clientId
            );
        } else {
            metrics.recordFailedEnrollment("cancellation_target_not_found");
        }
        return cancelled;
    }
}
