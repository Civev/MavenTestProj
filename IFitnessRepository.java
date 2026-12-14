package org.example.Fitness.repository;



import org.example.Fitness.models.Client;
import org.example.Fitness.models.Training;

import java.util.List;

public interface IFitnessRepository {

    void addTraining(Training training);

    Training getTraining(long id);

    List<Training> getAllTrainings();

    boolean addClientToTraining(long trainingId, Client client);

    boolean removeClientFromTraining(long trainingId, long clientId);
}
