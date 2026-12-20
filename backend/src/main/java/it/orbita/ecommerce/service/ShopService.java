package it.orbita.ecommerce.service;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.ShopProduct;
import it.orbita.ecommerce.dto.ShopProductPage;
import it.orbita.ecommerce.dto.ShopQuery;
import it.orbita.ecommerce.dto.ShopStorefrontResponse;
import it.orbita.product.dto.PublicFilters;

/**
 * Il negozio visto dal cliente. L'insegna si ricava dal dominio della richiesta; lingua e valuta
 * non attive nell'insegna ricadono su quelle predefinite.
 */
public interface ShopService {

    ShopStorefrontResponse storefront(String domain, @Nullable String language, @Nullable String currency);

    PublicFilters filters();

    ShopProductPage products(String domain, ShopQuery query);

    ShopProduct product(String domain, String code, @Nullable String language, @Nullable String currency);
}
