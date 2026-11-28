package org.example.Fitness.services;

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

    public boolean enrollClient(long trainingId, Client client) {
        return repository.addClientToTraining(trainingId, client);
    }

    public boolean removeClient(long trainingId, long clientId) {
        return repository.removeClientFromTraining(trainingId, clientId);
    }

}
