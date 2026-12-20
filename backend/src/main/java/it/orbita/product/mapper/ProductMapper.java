package it.orbita.product.mapper;

import java.util.List;

import org.mapstruct.Mapper;

import it.orbita.product.dto.AttributeValueResponse;
import it.orbita.product.dto.BrandResponse;
import it.orbita.product.dto.TranslationDto;
import it.orbita.product.entity.AttributeValue;
import it.orbita.product.entity.Brand;
import it.orbita.product.entity.ProductTranslation;

/** Conversioni semplici del catalogo; le risposte composte le assemblano i service. */
@Mapper
public interface ProductMapper {

    BrandResponse toResponse(Brand brand);

    List<BrandResponse> toBrandResponses(List<Brand> brands);

    AttributeValueResponse toResponse(AttributeValue value);

    List<AttributeValueResponse> toValueResponses(List<AttributeValue> values);

    TranslationDto toDto(ProductTranslation translation);

    default ProductTranslation toEntity(TranslationDto dto) {
        return new ProductTranslation(dto.language(), dto.title(), dto.description());
    }
}
