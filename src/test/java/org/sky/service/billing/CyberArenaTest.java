package org.sky.service.billing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.sky.service.exception.DuplicateSubscriptionException;
import org.sky.service.exception.InsufficientFundsException;
import org.sky.service.exception.InvalidEmailException;
import org.sky.service.exception.PromoCodeExpiredException;
import org.sky.service.exception.SubscriptionNotFoundException;
import org.sky.service.model.CorporateGamingSeat;
import org.sky.service.model.GamingSeat;
import org.sky.service.model.PromoCode;
import org.sky.service.model.UserGamingSeat;
import org.sky.service.model.VRGlasses;
import org.sky.service.service.impl.SmsNotification;

class CyberArenaTest {
  private static final String EMAIL = "guest@example.org";
  private final List<String> messages = new ArrayList<>();
  private final List<String> recipients = new ArrayList<>();
  private final CyberArena arena = new CyberArena((message, recipient) -> {
    messages.add(message);
    recipients.add(recipient);
  });

  @Test
  void findsOnlyVipBookingsWhoseFinalPriceIsStrictlyAboveThreshold() throws Exception {
    var withVr = new UserGamingSeat("Анна", 100, "VIP Zone", 300);
    withVr.addVR(new VRGlasses("Шлем", 7), 2); // 154,00
    var atThreshold = new CorporateGamingSeat("Команда", 50, "VIP Zone", 2, 300); // 140,00
    var discounted = new UserGamingSeat("Иван", 110, "VIP Zone", 300);
    discounted.addPromo(new PromoCode("HALF", 50, LocalDate.now().plusDays(1))); // 77,00
    var otherZone = new UserGamingSeat("Ольга", 1000, "Standard Zone", 1500);
    arena.registerSubscription(EMAIL, withVr);
    arena.registerSubscription("team@example.org", atThreshold);
    arena.registerSubscription("ivan@example.org", discounted);
    arena.registerSubscription("olga@example.org", otherZone);

    List<GamingSeat> clients = arena.findVipClients(new BigDecimal("140.00"));

    assertEquals(List.of(withVr), clients);
  }

  @Test
  void sumsCurrentPricesAcrossAllTariffsWithoutChargingAnyone() throws Exception {
    var standard = new UserGamingSeat("Анна", 10.01, "Standard Zone", 100);
    var vip = new UserGamingSeat("Иван", 10.02, "VIP Zone", 100);
    var team = new CorporateGamingSeat("Команда", 10.03, "BootCamp", 3, 100);
    team.addPromo(new PromoCode("TEN", 10, LocalDate.now().plusDays(1)));
    arena.registerSubscription(EMAIL, standard);
    arena.registerSubscription("ivan@example.org", vip);
    arena.registerSubscription("team@example.org", team);
    int ordersBefore = CyberArena.getTotalOrdersCount();
    BigDecimal paidBefore = CyberArena.getTotalRevenue();

    BigDecimal total = arena.calculateTotalRevenue();

    // 10,01 + 14,03 + 54,16
    assertEquals(new BigDecimal("78.20"), total);
    assertEquals(new BigDecimal("100.00"), team.getBalance());
    assertEquals(ordersBefore, CyberArena.getTotalOrdersCount());
    assertEquals(paidBefore, CyberArena.getTotalRevenue());
    assertTrue(messages.isEmpty());
  }

  @Test
  void largeRegistryTotalPreservesTheLastKopeck() throws Exception {
    arena.registerSubscription(EMAIL,
        new UserGamingSeat("Анна", 100_000_000_000_000d, GamingSeat.STANDARD_ZONE, 0));
    arena.registerSubscription("team@example.org",
        new UserGamingSeat("Иван", 0.01, GamingSeat.STANDARD_ZONE, 0));

    BigDecimal total = arena.calculateTotalRevenue();

    assertEquals(new BigDecimal("100000000000000.01"), total);
  }

  @Test
  void countsBookingsByTariffForBothClientTypes() throws DuplicateSubscriptionException {
    arena.registerSubscription(EMAIL, new UserGamingSeat("Анна", 100, "VIP Zone", 100));
    arena.registerSubscription("team@example.org",
        new CorporateGamingSeat("Команда", 100, "VIP Zone", 4, 1000));
    arena.registerSubscription("ivan@example.org",
        new UserGamingSeat("Иван", 100, "Standard Zone", 100));

    long vip = arena.countByZone("VIP Zone");
    long standard = arena.countByZone("Standard Zone");
    long bootcamp = arena.countByZone("BootCamp");

    assertEquals(2, vip);
    assertEquals(1, standard);
    assertEquals(0, bootcamp);
    assertEquals(3, arena.getRegisteredCount());
  }

  @Test
  void emptyRegistryHasNoVipClientsAndZeroRevenue() throws PromoCodeExpiredException {
    List<GamingSeat> vip = arena.findVipClients(BigDecimal.ZERO);
    BigDecimal total = arena.calculateTotalRevenue();

    assertTrue(vip.isEmpty());
    assertEquals(0, BigDecimal.ZERO.compareTo(total));
  }

  @Test
  void expiredVipPromoIsReportedByBothPriceQueries() throws DuplicateSubscriptionException {
    var seat = new UserGamingSeat("Иван", 100, "VIP Zone", 200);
    seat.addPromo(new PromoCode("OLD", 15, LocalDate.now().minusDays(1)));
    arena.registerSubscription(EMAIL, seat);

    assertThrows(PromoCodeExpiredException.class, () -> arena.findVipClients(BigDecimal.ZERO));
    assertThrows(PromoCodeExpiredException.class, arena::calculateTotalRevenue);
  }

  @Test
  void duplicateEmailPreservesOriginalBookingAndPaymentSendsOneReceipt() throws Exception {
    var original = new UserGamingSeat("Иван", 100, "Standard Zone", 125);
    var duplicate = new UserGamingSeat("Елена", 50, "Standard Zone", 80);
    arena.registerSubscription(EMAIL, original);
    int ordersBefore = CyberArena.getTotalOrdersCount();
    BigDecimal revenueBefore = CyberArena.getTotalRevenue();

    assertThrows(DuplicateSubscriptionException.class,
        () -> arena.registerSubscription("GUEST@example.org", duplicate));
    arena.processPaymentByEmail("Guest@example.org");

    assertEquals(new BigDecimal("25.00"), original.getBalance());
    assertEquals(new BigDecimal("80.00"), duplicate.getBalance());
    assertEquals(1, recipients.size());
    assertTrue(EMAIL.equalsIgnoreCase(recipients.get(0)));
    assertTrue(messages.get(0).contains("100.00"));
    assertEquals(ordersBefore + 1, CyberArena.getTotalOrdersCount());
    assertEquals(new BigDecimal("100.00"), CyberArena.getTotalRevenue().subtract(revenueBefore));
  }

  @Test
  void failedPaymentsLeaveBalancesReceiptsAndStatisticsIntact() throws DuplicateSubscriptionException {
    var team = new CorporateGamingSeat("Команда", 80, "BootCamp", 2, 319.99);
    var expired = new UserGamingSeat("Анна", 100, "Standard Zone", 200);
    expired.addPromo(new PromoCode("OLD", 10, LocalDate.now().minusDays(1)));
    arena.registerSubscription("team@example.org", team);
    arena.registerSubscription(EMAIL, expired);
    int ordersBefore = CyberArena.getTotalOrdersCount();
    BigDecimal revenueBefore = CyberArena.getTotalRevenue();

    assertThrows(SubscriptionNotFoundException.class,
        () -> arena.processPaymentByEmail("absent@example.org"));
    assertThrows(InsufficientFundsException.class,
        () -> arena.processPaymentByEmail("team@example.org"));
    assertThrows(PromoCodeExpiredException.class, () -> arena.processPaymentByEmail(EMAIL));

    assertEquals(new BigDecimal("319.99"), team.getBalance());
    assertEquals(new BigDecimal("200.00"), expired.getBalance());
    assertTrue(messages.isEmpty());
    assertEquals(ordersBefore, CyberArena.getTotalOrdersCount());
    assertEquals(revenueBefore, CyberArena.getTotalRevenue());
  }

  @Test
  void smsContactIsCheckedBeforeChargingTheBooking() throws Exception {
    var smsArena = new CyberArena(new SmsNotification());
    var seat = new UserGamingSeat("Анна", 100, "Standard Zone", 150);
    smsArena.registerSubscription(EMAIL, seat);

    assertThrows(IllegalArgumentException.class, () -> smsArena.processPaymentByEmail(EMAIL, "123"));
    BigDecimal balanceAfterFailure = seat.getBalance();
    smsArena.processPaymentByEmail(EMAIL, "+70000000000");

    assertEquals(new BigDecimal("150.00"), balanceAfterFailure);
    assertEquals(new BigDecimal("50.00"), seat.getBalance());
  }

  @Test
  void invalidEmailDoesNotRegisterBooking() {
    var seat = new UserGamingSeat("Анна", 100, "Standard Zone", 100);

    assertThrows(InvalidEmailException.class, () -> arena.registerSubscription("guest@example", seat));
    assertEquals(0, arena.getRegisteredCount());
  }
}
