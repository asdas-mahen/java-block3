package org.sky.service.service;

import java.time.LocalDate;
import java.util.List;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import net.datafaker.Faker;
import org.sky.service.billing.CyberArena;
import org.sky.service.exception.DuplicateSubscriptionException;
import org.sky.service.exception.InvalidEmailException;
import org.sky.service.model.CorporateGamingSeat;
import org.sky.service.model.GamingSeat;
import org.sky.service.model.PromoCode;
import org.sky.service.model.UserGamingSeat;
import org.sky.service.model.VRGlasses;

/** Генерирует клиентов клуба, чередуя типы брони и тарифные зоны. */
@RequiredArgsConstructor
public final class BookingGenerator {
  private static final List<String> ZONES =
      List.of(GamingSeat.STANDARD_ZONE, GamingSeat.VIP_ZONE, GamingSeat.BOOTCAMP_ZONE);
  private static final VRGlasses CLUB_HEADSET = new VRGlasses("VR-очки клуба", 25);
  @NonNull private final Faker faker;

  public void registerClients(CyberArena arena, int count) {
    if (count < 0) {
      throw new IllegalArgumentException("Количество новых клиентов не может быть отрицательным.");
    }
    LocalDate expiry = LocalDate.now().plusMonths(1);
    PromoCode clubDiscount = new PromoCode("CLUB5", 5, expiry);
    PromoCode teamDiscount = new PromoCode("TEAM10", 10, expiry);
    int startingCount = arena.getRegisteredCount();

    for (int i = 0; i < count; i++) {
      int index = startingCount + i;
      String owner = faker.name().fullName();
      String zone = ZONES.get(index % ZONES.size());
      int basePrice = faker.number().numberBetween(800, 2001);
      GamingSeat seat;
      if (index % 2 == 0) {
        seat = UserGamingSeat.builder()
            .ownerName(owner).basePrice(basePrice).zone(zone).balance(5000).build();
        if (faker.random().nextBoolean()) {
          seat.addVR(CLUB_HEADSET, faker.number().numberBetween(1, 31));
        }
      } else {
        seat = CorporateGamingSeat.builder()
            .ownerName(owner).basePrice(basePrice).zone(zone).balance(30000)
            .seatCount(faker.number().numberBetween(3, 7)).promo(teamDiscount).build();
      }
      if (faker.random().nextBoolean()) {
        seat.addPromo(clubDiscount);
      }
      registerWithUniqueEmail(arena, seat);
    }
  }

  private void registerWithUniqueEmail(CyberArena arena, GamingSeat seat) {
    String email = faker.internet().emailAddress();
    long suffix = arena.getRegisteredCount() + 1L;
    while (true) {
      try {
        arena.registerSubscription(email, seat);
        return;
      } catch (DuplicateSubscriptionException | InvalidEmailException rejected) {
        // Существующие брони сохраняются даже при повторном запуске генератора.
        email = "player-" + suffix++ + "@example.org";
      }
    }
  }
}
