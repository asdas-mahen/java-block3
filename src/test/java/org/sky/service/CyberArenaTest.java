package org.sky.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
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
import org.sky.service.service.impl.SmsNotification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CyberArenaTest {
    private static final String EMAIL = "guest@example.org";

    @Test
    void personalVipBookingIncludesEveryVrRental() throws Exception {
        var seat = new UserGamingSeat("Анна", 1200, "VIP Zone", 2000);
        seat.addVR(new VRGlasses("Шлем A", 25), 10);
        seat.addVR(new VRGlasses("Шлем B", 12.50), 2);

        assertMoney("1955.00", seat.calculateBillingPrice());
    }

    @Test
    void bothBookingTypesApplyDiscountsInSequenceThroughExpiryDate() throws Exception {
        var personal = new UserGamingSeat("Иван", 100, "Standard Zone", 100);
        var team = new CorporateGamingSeat("Команда", 10.01, "BootCamp", 5, 100);
        assertThrows(UnsupportedOperationException.class,
                () -> team.addVR(new VRGlasses("VR", 25), 10));
        var tenPercent = new PromoCode("TEN", 10, LocalDate.now());
        var twentyPercent = new PromoCode("TWENTY", 20, LocalDate.now().plusDays(1));

        for (var seat : List.of(personal, team)) {
            seat.addPromo(tenPercent);
            seat.addPromo(twentyPercent);
        }
        assertMoney("72.00", personal.calculateBillingPrice());
        assertMoney("72.07", team.calculateBillingPrice());
    }

    @Test
    void duplicateEmailPreservesOriginalBookingAndPaymentSendsOneReceipt() throws Exception {
        List<String> recipients = new ArrayList<>();
        var arena = new CyberArena((message, recipient) -> {
            assertFalse(message.isBlank());
            recipients.add(recipient);
        });
        var original = new UserGamingSeat("Иван", 100, "Standard Zone", 125);
        var duplicate = new UserGamingSeat("Елена", 50, "Standard Zone", 80);
        arena.registerSubscription(EMAIL, original);
        assertThrows(DuplicateSubscriptionException.class,
                () -> arena.registerSubscription("GUEST@example.org", duplicate));
        int ordersBefore = CyberArena.getTotalOrdersCount();
        BigDecimal revenueBefore = CyberArena.getTotalRevenue();

        arena.processPaymentByEmail("Guest@example.org");

        assertMoney("25", original.getBalance());
        assertMoney("80", duplicate.getBalance());
        assertEquals(1, recipients.size());
        assertTrue(EMAIL.equalsIgnoreCase(recipients.get(0)));
        assertEquals(ordersBefore + 1, CyberArena.getTotalOrdersCount());
        assertMoney("100", CyberArena.getTotalRevenue().subtract(revenueBefore));
    }

    @Test
    void failedPaymentsLeaveBalancesReceiptsAndStatisticsIntact() throws Exception {
        List<String> receipts = new ArrayList<>();
        var arena = new CyberArena((message, recipient) -> receipts.add(message));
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

        assertMoney("319.99", team.getBalance());
        assertMoney("200", expired.getBalance());
        assertTrue(receipts.isEmpty());
        assertEquals(ordersBefore, CyberArena.getTotalOrdersCount());
        assertEquals(0, revenueBefore.compareTo(CyberArena.getTotalRevenue()));
    }

    @Test
    void smsContactIsCheckedBeforeChargingTheBooking() throws Exception {
        var arena = new CyberArena(new SmsNotification());
        var seat = new UserGamingSeat("Анна", 100, "Standard Zone", 150);
        arena.registerSubscription(EMAIL, seat);

        assertThrows(IllegalArgumentException.class, () -> arena.processPaymentByEmail(EMAIL, "123"));
        assertMoney("150", seat.getBalance());
        arena.processPaymentByEmail(EMAIL, "+70000000000");
        assertMoney("50", seat.getBalance());
    }

    @Test
    void invalidBookingPromoAndEmailAreRejected() {
        var arena = new CyberArena((message, recipient) -> {});
        var seat = new UserGamingSeat("Анна", 100, "Standard Zone", 100);
        for (double invalidPrice : new double[] {-1, 0, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(InvalidSubscriptionException.class,
                    () -> new UserGamingSeat("Анна", invalidPrice, "Standard Zone", 100));
        }
        assertThrows(InvalidSubscriptionException.class,
                () -> new UserGamingSeat("  ", 100, "Standard Zone", 100));
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        assertThrows(InvalidPromoCodeException.class, () -> new PromoCode("BAD CODE", 10, tomorrow));
        assertThrows(InvalidPromoCodeException.class, () -> new PromoCode("BONUS", 101, tomorrow));
        assertThrows(IllegalArgumentException.class, () -> seat.addPromo(null));
        assertThrows(InvalidEmailException.class, () -> arena.registerSubscription("guest@example", seat));
    }

    private static void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "Ожидалось " + expected + ", получено " + actual);
    }
}
