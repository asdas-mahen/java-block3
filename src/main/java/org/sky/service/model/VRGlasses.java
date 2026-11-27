package org.sky.service.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** VR-очки с ценой аренды за минуту. */
public final class VRGlasses {
  private final String name;
  private final BigDecimal pricePerMinute;

  public VRGlasses(String name, double pricePerMinute) {
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException("Название VR-очков должно быть заполнено.");
    }
    if (!Double.isFinite(pricePerMinute) || pricePerMinute < 0) {
      throw new IllegalArgumentException("Цена минуты должна быть конечной и неотрицательной.");
    }
    this.name = name.strip();
    this.pricePerMinute = BigDecimal.valueOf(pricePerMinute).setScale(2, RoundingMode.HALF_UP);
  }

  public String getName() {
    return name;
  }

  public BigDecimal getPricePerMinute() {
    return pricePerMinute;
  }
}
