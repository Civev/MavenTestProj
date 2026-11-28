package org.example.Fitness.models;

import java.util.ArrayList;
import java.util.List;

public class Training {
    public long Id;
    public String Name;
    public Trainer Trainer;
    public int MaxParticipants;
    public List<Client> Clients;

    public Training(long id, String name, Trainer trainer, int maxParticipants) {
        this.Id = id;
        this.Name = name;
        this.Trainer = trainer;
        this.MaxParticipants = maxParticipants;
        this.Clients = new ArrayList<>();
    }

}
