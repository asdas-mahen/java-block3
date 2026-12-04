package org.sky.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import net.datafaker.Faker;
import org.sky.service.billing.CyberArena;
import org.sky.service.exception.PromoCodeExpiredException;
import org.sky.service.model.GamingSeat;
import org.sky.service.service.BookingGenerator;
import org.sky.service.service.impl.EmailNotification;

public final class Main {
  private Main() {}

  public static void main(String[] args) throws PromoCodeExpiredException {
    CyberArena arena = new CyberArena(new EmailNotification());
    BookingGenerator generator = new BookingGenerator(new Faker(Locale.ENGLISH));
    generator.registerClients(arena, 50);

    System.out.println("Компьютерный клуб. Блок 3, часть 2. Вариант 27");
    System.out.println("Зарегистрировано клиентов: " + arena.getRegisteredCount());
    for (String zone : List.of(GamingSeat.STANDARD_ZONE, GamingSeat.VIP_ZONE, GamingSeat.BOOTCAMP_ZONE)) {
      System.out.printf("  %s: %d%n", zone, arena.countByZone(zone));
    }
    System.out.println("Расчётная выручка по всем броням: " + arena.calculateTotalRevenue() + " руб.");

    BigDecimal minimum = new BigDecimal("2000.00");
    List<GamingSeat> vipClients = arena.findVipClients(minimum);
    System.out.printf("%nVIP-клиенты с чеком дороже %s руб.: %d%n", minimum, vipClients.size());
    for (GamingSeat client : vipClients) {
      System.out.printf("  %s - %s руб.%n", client.getOwnerName(), client.calculateBillingPrice());
    }
  }
}
