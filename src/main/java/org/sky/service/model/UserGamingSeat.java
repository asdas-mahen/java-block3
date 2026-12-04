package org.sky.service.model;

import java.math.BigDecimal;
import java.util.List;
import lombok.Builder;
import lombok.Singular;
import org.sky.service.exception.PromoCodeExpiredException;

/** Индивидуальная бронь одного места с возможностью аренды VR-очков. */
public final class UserGamingSeat extends GamingSeat {
  private BigDecimal vrRentalCost = BigDecimal.ZERO;

  public UserGamingSeat(String ownerName, double basePrice, String zone, double balance) {
    super(ownerName, basePrice, zone, balance);
  }

  @Builder
  private UserGamingSeat(String ownerName, double basePrice, String zone, double balance,
                         @Singular("promo") List<PromoCode> promos) {
    this(ownerName, basePrice, zone, balance);
    promos.forEach(this::addPromo);
  }

  @Override
  public void addVR(VRGlasses glasses, int minutes) {
    if (glasses == null || minutes <= 0) {
      throw new IllegalArgumentException("Для аренды нужны VR-очки и положительное число минут.");
    }
    BigDecimal rentalPrice = glasses.getPricePerMinute().multiply(BigDecimal.valueOf(minutes));
    vrRentalCost = vrRentalCost.add(rentalPrice);
  }

  @Override
  public BigDecimal calculateBillingPrice() throws PromoCodeExpiredException {
    return applyPromos(calculateSeatsPrice(1).add(vrRentalCost));
  }
}
