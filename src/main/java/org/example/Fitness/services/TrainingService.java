package org.example.Fitness.services;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.example.Fitness.repository.IFitnessRepository;
import org.example.Fitness.models.Training;
import org.example.Fitness.models.Client;

import java.util.List;

public class TrainingService {

    private final IFitnessRepository repository;

    public TrainingService(IFitnessRepository repository) {
        this.repository = repository;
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

    private static final Logger logger =
            LoggerFactory.getLogger(TrainingService.class);

    public boolean enrollClient(long trainingId, Client client) {

        Training training = repository.getTraining(trainingId);

        if (training == null) {
            logger.warn(
                    "Cannot enroll client {}: training {} not found",
                    client.Id,
                    trainingId
            );
            return false;
        }

        if (training.Clients.size() >= training.MaxParticipants) {
            logger.warn(
                    "Cannot enroll client {}: no available places in training {}",
                    client.Id,
                    trainingId
            );
            return false;
        }

        try {
            boolean result = repository.addClientToTraining(trainingId, client);

            if (result) {
                logger.info(
                        "Client {} successfully enrolled in training {}",
                        client.Id,
                        trainingId
                );
            }

            return result;

        } catch (RuntimeException exception) {
            logger.error(
                    "Unexpected error while enrolling client {} in training {}",
                    client.Id,
                    trainingId,
                    exception
            );

            throw exception;
        }
    }

    public boolean removeClient(long trainingId, long clientId) {
        return repository.removeClientFromTraining(trainingId, clientId);
    }

}
