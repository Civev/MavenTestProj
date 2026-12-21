package org.example.Fitness.services;

public class ConsoleNotificationService implements NotificationService {

    @Override
    public void sendNotification(String message) {
        System.out.println("Notification: " + message);
    }
}
