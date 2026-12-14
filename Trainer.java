package org.example.Fitness.models;


public class Trainer {
    public long Id;
    public String Name;
    public int Exp;
    public String[] Spec;

    public Trainer(long id, String name, int exp, String[] spec) {
        this.Id = id;
        this.Name = name;
        this.Exp = exp;
        this.Spec = spec;
    }

}
