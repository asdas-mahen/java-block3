package org.sky.service.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import org.sky.service.exception.InsufficientFundsException;
import org.sky.service.exception.InvalidSubscriptionException;
import org.sky.service.exception.PromoCodeExpiredException;

/** Бронь компьютерного клуба с тарифом за место и балансом для оплаты. */
public abstract class GamingSeat {
  public static final String STANDARD_ZONE = "Standard Zone";
  public static final String VIP_ZONE = "VIP Zone";
  public static final String BOOTCAMP_ZONE = "BootCamp";

  @Getter
  private final String ownerName;
  private final BigDecimal basePrice;
  @Getter
  private final String zone;
  private final BigDecimal zoneMultiplier;
  private final List<PromoCode> appliedPromos = new ArrayList<>();
  @Getter
  private BigDecimal balance;

  protected GamingSeat(String ownerName, double basePrice, String zone, double balance) {
    if (ownerName == null || ownerName.isBlank()) {
      throw new InvalidSubscriptionException("Имя владельца брони должно быть заполнено.");
    }
    if (!Double.isFinite(basePrice) || basePrice <= 0) {
      throw new InvalidSubscriptionException("Базовая цена должна быть положительной.");
    }
    if (!Double.isFinite(balance) || balance < 0) {
      throw new InvalidSubscriptionException("Начальный баланс должен быть неотрицательным.");
    }
    this.ownerName = ownerName.strip();
    this.basePrice = BigDecimal.valueOf(basePrice).setScale(2, RoundingMode.HALF_UP);
    if (this.basePrice.signum() == 0) {
      throw new InvalidSubscriptionException("Базовая цена должна составлять хотя бы одну копейку.");
    }
    this.zone = zone == null ? "" : zone.strip();
    this.zoneMultiplier = switch (this.zone) {
      case STANDARD_ZONE -> BigDecimal.ONE;
      case VIP_ZONE -> new BigDecimal("1.4");
      case BOOTCAMP_ZONE -> BigDecimal.valueOf(2);
      default -> throw new InvalidSubscriptionException("Неизвестная игровая зона: " + zone);
    };
    this.balance = BigDecimal.valueOf(balance).setScale(2, RoundingMode.HALF_UP);
  }

  public void debit(BigDecimal amount) throws InsufficientFundsException {
    if (amount == null || amount.signum() < 0) {
      throw new IllegalArgumentException("Сумма списания должна быть неотрицательной.");
    }
    BigDecimal payment = amount.setScale(2, RoundingMode.UNNECESSARY);
    if (balance.compareTo(payment) < 0) {
      throw new InsufficientFundsException(
          "Для оплаты нужно " + payment + " руб., доступно " + balance + " руб.");
    }
    balance = balance.subtract(payment);
  }

  public void addPromo(PromoCode promo) {
    if (promo == null) {
      throw new IllegalArgumentException("Укажите промокод для добавления.");
    }
    appliedPromos.add(promo);
  }

  protected final BigDecimal calculateSeatsPrice(int seatCount) {
    return basePrice.multiply(zoneMultiplier).multiply(BigDecimal.valueOf(seatCount));
  }

  /**
   * Скидки применяются в порядке добавления. Каждая уменьшает остаток по формуле
   * сумма × (100 − скидка) / 100. Итог округляется до копеек после всех скидок.
   */
  protected final BigDecimal applyPromos(BigDecimal subtotal) throws PromoCodeExpiredException {
    LocalDate today = LocalDate.now();
    for (PromoCode promo : appliedPromos) {
      subtotal = promo.applyTo(subtotal, today);
    }
    return subtotal.setScale(2, RoundingMode.HALF_UP);
  }

  public abstract BigDecimal calculateBillingPrice() throws PromoCodeExpiredException;

  /** Добавляет одну минуту аренды по умолчанию. */
  public final void addVR(VRGlasses glasses) {
    addVR(glasses, 1);
  }

  public abstract void addVR(VRGlasses glasses, int minutes);
}
