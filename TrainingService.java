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

    public TrainingService(
            IFitnessRepository repository,
            ApplicationConfig config
    ) {
        this(
                repository,
                new MetricsService(new SimpleMeterRegistry()),
                config
        );
    }

    public TrainingService(
            IFitnessRepository repository,
            MetricsService metrics,
            ApplicationConfig config
    ) {
        this.repository = repository;
        this.metrics = metrics;
        this.config = config;
    }

    public void createTraining(Training training) {
        repository.addTraining(training);
    }

    public Training getTraining(long id) {
        return repository.getTraining(id);
    }

    public List<Training> getAllTrainings() {
        return repository.getAllTrainings();
    }

    public boolean enrollClient(long trainingId, Client client) {
        metrics.recordEnrollmentAttempt();

        Training training = repository.getTraining(trainingId);
        if (training == null) {
            logger.warn(
                    "Cannot enroll client {}: training {} not found",
                    client.Id,
                    trainingId
            );
            return false;
        }

        int trainingLimit = Math.min(
                training.MaxParticipants,
                config.getMaxTrainingParticipants()
        );

        if (training.Clients.size() >= trainingLimit) {
            metrics.recordFullTraining();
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
            return false;
        }

        boolean result = repository.addClientToTraining(trainingId, client);
        if (result) {
            metrics.recordSuccessfulEnrollment();
            logger.info(
                    "Client {} successfully enrolled in training {}",
                    client.Id,
                    trainingId
            );
        }
        return result;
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
        }
        return cancelled;
    }
}
