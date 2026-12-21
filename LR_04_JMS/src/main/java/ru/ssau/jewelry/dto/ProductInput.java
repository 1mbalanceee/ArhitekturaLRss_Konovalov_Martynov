package ru.ssau.jewelry.dto;

import java.math.BigDecimal;

public interface ProductInput {
    String getSku();
    String getName();
    String getMetal();
    Integer getFineness();
    BigDecimal getWeightGrams();
    BigDecimal getPrice();
    Integer getStock();
    Long getCategoryId();
}
