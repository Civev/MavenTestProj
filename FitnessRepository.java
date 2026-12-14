package org.example.Fitness.repository;

import org.example.Fitness.models.Client;
import org.example.Fitness.models.Training;

import java.util.ArrayList;
import java.util.List;

public class FitnessRepository implements IFitnessRepository {

    private final List<Training> trainings;

    public FitnessRepository() {
        this.trainings = new ArrayList<>();
    }

    @Override
    public void addTraining(Training training) {
        trainings.add(training);
    }

    @Override
    public Training getTraining(long id) {
        for (Training training : trainings) {
            if (training.Id == id) {
                return training;
            }
        }

        return null;
    }

    @Override
    public List<Training> getAllTrainings() {
        return trainings;
    }

    @Override
    public boolean addClientToTraining(long trainingId, Client client) {

        Training training = getTraining(trainingId);

        if (training == null) {
            return false;
        }

        if (training.Clients.size() >= training.MaxParticipants) {
            return false;
        }

        for (Client existingClient : training.Clients) {
            if (existingClient.Id == client.Id) {
                return false;
            }
        }

        training.Clients.add(client);

        return true;
    }

    @Override
    public boolean removeClientFromTraining(long trainingId, long clientId) {

        Training training = getTraining(trainingId);

        if (training == null) {
            return false;
        }

        for (Client client : training.Clients) {
            if (client.Id == clientId) {
                training.Clients.remove(client);
                return true;
            }
        }

        return false;
    }
}
