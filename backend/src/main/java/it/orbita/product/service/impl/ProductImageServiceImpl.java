package it.orbita.product.service.impl;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.appearance.dto.MediaResponse;
import it.orbita.appearance.dto.MediaUpload;
import it.orbita.appearance.model.MediaKind;
import it.orbita.appearance.service.MediaService;
import it.orbita.product.dao.ProductImageRepository;
import it.orbita.product.dao.ProductRepository;
import it.orbita.product.dao.ProductVariantRepository;
import it.orbita.product.dto.ProductImageRequest;
import it.orbita.product.dto.ProductImageResponse;
import it.orbita.product.entity.ProductImage;
import it.orbita.product.entity.ProductVariant;
import it.orbita.product.exception.ProductErrorCode;
import it.orbita.product.service.ProductImageService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantContext;

/** Foto dei prodotti: il file sta nel modulo aspetto, qui restano posizione, variante e testo alternativo. */
@Service
@Transactional(readOnly = true)
class ProductImageServiceImpl implements ProductImageService {

    static final String MEDIA_URL = "/api/v1/media/";

    private final ProductImageRepository images;
    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final MediaService media;

    ProductImageServiceImpl(
            ProductImageRepository images,
            ProductRepository products,
            ProductVariantRepository variants,
            MediaService media) {
        this.images = images;
        this.products = products;
        this.variants = variants;
        this.media = media;
    }

    @Override
    public List<ProductImageResponse> list(UUID productId) {
        requireProduct(productId);
        return images.findByProductIdOrderByPositionAscCreatedAtAsc(productId).stream()
                .map(ProductImageServiceImpl::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ProductImageResponse add(UUID productId, @Nullable UUID variantId, @Nullable String filename, byte[] bytes) {
        requireProduct(productId);
        requireVariantOf(productId, variantId);
        MediaResponse stored =
                media.upload(new MediaUpload(MediaKind.PRODUCT, TenantContext.require(), filename, bytes));
        int position =
                images.findByProductIdOrderByPositionAscCreatedAtAsc(productId).size();
        return toResponse(images.save(new ProductImage(productId, stored.id(), variantId, position, null)));
    }

    @Override
    @Transactional
    public ProductImageResponse update(UUID productId, UUID imageId, ProductImageRequest request) {
        ProductImage image = find(productId, imageId);
        requireVariantOf(productId, request.variantId());
        image.update(request.variantId(), request.position(), request.alt());
        return toResponse(image);
    }

    @Override
    @Transactional
    public void delete(UUID productId, UUID imageId) {
        images.delete(find(productId, imageId));
    }

    private ProductImage find(UUID productId, UUID imageId) {
        return images.findById(imageId)
                .filter(image -> image.getProductId().equals(productId))
                .orElseThrow(() -> new ResourceNotFoundException("Immagine", imageId));
    }

    private void requireProduct(UUID productId) {
        if (!products.existsById(productId)) {
            throw new ResourceNotFoundException("Prodotto", productId);
        }
    }

    private void requireVariantOf(UUID productId, @Nullable UUID variantId) {
        if (variantId == null) {
            return;
        }
        ProductVariant variant =
                variants.findById(variantId).orElseThrow(() -> new ResourceNotFoundException("Variante", variantId));
        if (!variant.getProductId().equals(productId)) {
            throw new BusinessRuleException(
                    ProductErrorCode.INVALID_VARIANT_VALUES, "La variante non e' di questo prodotto");
        }
    }

    private static ProductImageResponse toResponse(ProductImage image) {
        return new ProductImageResponse(
                image.getId(),
                image.getProductId(),
                image.getVariantId(),
                image.getPosition(),
                image.getAlt(),
                MEDIA_URL + image.getMediaId());
    }
}
