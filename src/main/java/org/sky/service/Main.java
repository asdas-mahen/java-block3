package org.sky.service;

import java.time.LocalDate;
import org.sky.service.billing.CyberArena;
import org.sky.service.exception.DuplicateSubscriptionException;
import org.sky.service.exception.InsufficientFundsException;
import org.sky.service.exception.InvalidEmailException;
import org.sky.service.exception.InvalidPromoCodeException;
import org.sky.service.exception.InvalidSubscriptionException;
import org.sky.service.exception.PromoCodeExpiredException;
import org.sky.service.exception.SubscriptionNotFoundException;
import org.sky.service.model.CorporateGamingSeat;
import org.sky.service.model.PromoCode;
import org.sky.service.model.UserGamingSeat;
import org.sky.service.model.VRGlasses;
import org.sky.service.service.impl.EmailNotification;

public final class Main {
  private static final String PLAYER_EMAIL = "anna@example.com";
  private static final String TEAM_EMAIL = "team@example.com";

  private Main() {}

  public static void main(String[] args) {
    System.out.println("Компьютерный клуб. Блок 3, часть 1. Вариант 27");
    CyberArena arena = new CyberArena(new EmailNotification());
    LocalDate today = LocalDate.now();
    LocalDate validUntil = today.plusMonths(1);

    UserGamingSeat player = new UserGamingSeat("Анна", 1200, "VIP Zone", 5000);
    player.addVR(new VRGlasses("VR-очки клуба", 25), 10);
    player.addPromo(new PromoCode("VIP10", 10, validUntil));
    player.addPromo(new PromoCode("CLUB5", 5, validUntil));

    CorporateGamingSeat team = new CorporateGamingSeat("Команда «Вектор»", 1200, "BootCamp", 5, 12000);
    team.addPromo(new PromoCode("TEAM20", 20, validUntil));
    team.addPromo(new PromoCode("CAMP10", 10, validUntil));

    try {
      arena.registerSubscription(PLAYER_EMAIL, player);
      arena.registerSubscription(TEAM_EMAIL, team);
      System.out.println("\nЛичная бронь VIP с арендой VR на 10 минут");
      arena.processPaymentByEmail(PLAYER_EMAIL);

      try {
        arena.processPaymentByEmail("missing@example.com");
      } catch (SubscriptionNotFoundException e) {
        System.out.println("Поиск брони: " + e.getMessage());
      }

      System.out.println("\nКомандная бронь на пять мест в BootCamp");
      arena.processPaymentByEmail(TEAM_EMAIL);
      try {
        arena.processPaymentByEmail(TEAM_EMAIL);
      } catch (InsufficientFundsException e) {
        System.out.println("Повторная оплата команды: " + e.getMessage());
      }

      player.addPromo(new PromoCode("OLD15", 15, today.minusDays(1)));
      try {
        arena.processPaymentByEmail(PLAYER_EMAIL);
      } catch (PromoCodeExpiredException e) {
        System.out.println("Оплата со старым промокодом: " + e.getMessage());
      }

      demonstrateInvalidInput(arena, player, validUntil);
    } catch (DuplicateSubscriptionException | SubscriptionNotFoundException
             | PromoCodeExpiredException | InsufficientFundsException e) {
      System.out.println("Не удалось оформить демонстрационную бронь: " + e.getMessage());
    } finally {
      CyberArena.printGlobalStats();
    }
  }

  private static void demonstrateInvalidInput(CyberArena arena, UserGamingSeat player, LocalDate validUntil)
      throws DuplicateSubscriptionException {
    try {
      new UserGamingSeat("Иван", -100, "Standard Zone", 500);
    } catch (InvalidSubscriptionException e) {
      System.out.println("Создание брони: " + e.getMessage());
    }
    try {
      player.addPromo(new PromoCode("BAD CODE", 10, validUntil));
    } catch (InvalidPromoCodeException e) {
      System.out.println("Добавление промокода: " + e.getMessage());
    }
    try {
      arena.registerSubscription(PLAYER_EMAIL, player);
    } catch (DuplicateSubscriptionException e) {
      System.out.println("Повторная регистрация: " + e.getMessage());
    }
    try {
      arena.registerSubscription("anna.example.com", player);
    } catch (InvalidEmailException e) {
      System.out.println("Регистрация с ошибкой в адресе: " + e.getMessage());
    }
  }
}
