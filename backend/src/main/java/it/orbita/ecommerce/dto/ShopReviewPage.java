package it.orbita.ecommerce.dto;

import java.util.List;

/** Recensioni pubblicate di un prodotto, dalla piu' recente. */
public record ShopReviewPage(List<ShopReview> items, long total, int page, int size) {}
