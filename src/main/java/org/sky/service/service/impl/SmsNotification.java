package org.sky.service.service.impl;

import java.util.regex.Pattern;
import org.sky.service.service.NotificationService;

public final class SmsNotification implements NotificationService {
  private static final Pattern PHONE = Pattern.compile("(?:\\+7|8)[0-9]{10}");

  @Override
  public void validateRecipient(String recipient) {
    if (recipient == null || !PHONE.matcher(recipient).matches()) {
      throw new IllegalArgumentException("Некорректный номер для отправки SMS: " + recipient);
    }
  }

  @Override
  public void sendNotification(String message, String recipient) {
    validateRecipient(recipient);
    System.out.printf("[SMS] %s — %s%n", recipient, message);
  }
}
