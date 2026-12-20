package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 1 euro vale {@code rate} unita' della valuta, alla data indicata. */
public record ExchangeRateResponse(String currency, BigDecimal rate, LocalDate rateDate, String source) {}
