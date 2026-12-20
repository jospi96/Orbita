package it.orbita.product.dto;

import java.util.List;

/**
 * Esito dell'import CSV, in anteprima o applicato. Con errori non viene scritto nulla.
 *
 * @param applied vero se le modifiche sono state salvate
 */
public record ImportReportResponse(
        boolean applied,
        int rows,
        int productsCreated,
        int productsUpdated,
        int variantsCreated,
        int variantsUpdated,
        List<String> brandsCreated,
        List<String> attributeValuesCreated,
        List<String> categoriesCreated,
        List<ImportRowError> errors) {}
