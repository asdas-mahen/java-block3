package org.sky.service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.datafaker.Faker;
import org.junit.jupiter.api.Test;
import org.sky.service.billing.CyberArena;
import org.sky.service.exception.PromoCodeExpiredException;
import org.sky.service.model.GamingSeat;
import org.sky.service.service.impl.EmailNotification;

class BookingGeneratorTest {
  @Test
  void repeatedGeneratedEmailsStillProduceNewBookings() throws PromoCodeExpiredException {
    var arena = new CyberArena(new EmailNotification());
    var first = new BookingGenerator(new Faker(Locale.ENGLISH, new Random(27)));
    var repeat = new BookingGenerator(new Faker(Locale.ENGLISH, new Random(27)));
    first.registerClients(arena, 50);
    List<GamingSeat> originalVips = arena.findVipClients(BigDecimal.ZERO);

    repeat.registerClients(arena, 50);

    assertEquals(100, arena.getRegisteredCount());
    assertEquals(17, originalVips.size());
    assertTrue(arena.findVipClients(BigDecimal.ZERO).containsAll(originalVips));
  }
}
