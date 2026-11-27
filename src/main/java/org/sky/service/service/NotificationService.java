package org.sky.service.service;

@FunctionalInterface
public interface NotificationService {
  void sendNotification(String message, String recipient);

  default void validateRecipient(String recipient) {
    if (recipient == null || recipient.isBlank()) {
      throw new IllegalArgumentException("Укажите получателя чека.");
    }
  }
}
