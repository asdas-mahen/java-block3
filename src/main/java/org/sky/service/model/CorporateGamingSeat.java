package org.sky.service.model;

import java.math.BigDecimal;
import org.sky.service.exception.InvalidSubscriptionException;
import org.sky.service.exception.PromoCodeExpiredException;

/** Групповая бронь. Баланс соответствует доступному лимиту организации. */
public final class CorporateGamingSeat extends GamingSeat {
  private final int seatCount;

  public CorporateGamingSeat(String ownerName, double basePrice, String zone, int seatCount,
                            double balance) {
    super(ownerName, basePrice, zone, balance);
    if (seatCount < 1) {
      throw new InvalidSubscriptionException("Для корпоративной брони требуется хотя бы одно место.");
    }
    this.seatCount = seatCount;
  }

  @Override
  public BigDecimal calculateBillingPrice() throws PromoCodeExpiredException {
    return applyPromos(calculateSeatsPrice(seatCount));
  }

  @Override
  public void addVR(VRGlasses glasses, int minutes) {
    throw new UnsupportedOperationException("Для корпоративной брони аренда VR недоступна.");
  }
}
