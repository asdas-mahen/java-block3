package org.sky.service.billing;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.sky.service.exception.DuplicateSubscriptionException;
import org.sky.service.exception.InsufficientFundsException;
import org.sky.service.exception.PromoCodeExpiredException;
import org.sky.service.exception.SubscriptionNotFoundException;
import org.sky.service.model.EmailAddress;
import org.sky.service.model.GamingSeat;
import org.sky.service.service.NotificationService;

/** Касса клуба. В реестре каждому адресу соответствует одна бронь. */
public final class CyberArena {
  private final Map<String, GamingSeat> database = new HashMap<>();
  private final NotificationService notificationService;
  private static int totalOrdersCount;
  private static BigDecimal totalRevenue = new BigDecimal("0.00");

  public CyberArena(NotificationService notificationService) {
    this.notificationService = Objects.requireNonNull(notificationService, "Нужна служба уведомлений.");
  }

  public void registerSubscription(String email, GamingSeat seat) throws DuplicateSubscriptionException {
    String key = EmailAddress.normalize(email);
    Objects.requireNonNull(seat, "Укажите регистрируемую бронь.");
    if (database.containsKey(key)) {
      throw new DuplicateSubscriptionException("Бронь на адрес " + email + " уже зарегистрирована.");
    }
    database.put(key, seat);
  }

  public void processPaymentByEmail(String email)
      throws SubscriptionNotFoundException, PromoCodeExpiredException, InsufficientFundsException {
    processPaymentByEmail(email, email);
  }

  /** Позволяет отправить чек на отдельный контакт, например на телефон для SMS. */
  public void processPaymentByEmail(String email, String receiptContact)
      throws SubscriptionNotFoundException, PromoCodeExpiredException, InsufficientFundsException {
    GamingSeat seat = database.get(EmailAddress.normalize(email));
    if (seat == null) {
      throw new SubscriptionNotFoundException("Бронь для " + email + " в CyberArena не найдена.");
    }
    notificationService.validateRecipient(receiptContact);
    BigDecimal price = seat.calculateBillingPrice();
    seat.debit(price);
    totalOrdersCount++;
    totalRevenue = totalRevenue.add(price);

    String receipt = "Бронь оплачена. Клиент: " + seat.getOwnerName()
        + ". Сумма: " + price + " руб. Остаток: " + seat.getBalance() + " руб.";
    notificationService.sendNotification(receipt, receiptContact);
  }

  public static int getTotalOrdersCount() {
    return totalOrdersCount;
  }

  public static BigDecimal getTotalRevenue() {
    return totalRevenue;
  }

  public static void printGlobalStats() {
    System.out.printf("Оплачено заказов: %d. Выручка клуба: %s руб.%n", totalOrdersCount, totalRevenue);
  }
}
