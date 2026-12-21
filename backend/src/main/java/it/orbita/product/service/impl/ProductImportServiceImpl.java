package it.orbita.product.service.impl;

import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import it.orbita.product.dao.AttributeValueRepository;
import it.orbita.product.dao.BrandRepository;
import it.orbita.product.dao.ProductAttributeRepository;
import it.orbita.product.dao.ProductRepository;
import it.orbita.product.dao.ProductVariantRepository;
import it.orbita.product.dto.AttributeValueRequest;
import it.orbita.product.dto.BrandRequest;
import it.orbita.product.dto.ImportReportResponse;
import it.orbita.product.dto.ImportRowError;
import it.orbita.product.dto.NewVariantRequest;
import it.orbita.product.dto.ProductAttributeRequest;
import it.orbita.product.dto.ProductCategoryRequest;
import it.orbita.product.dto.ProductCategoryResponse;
import it.orbita.product.dto.ProductRequest;
import it.orbita.product.dto.ProductResponse;
import it.orbita.product.dto.ProductStatusRequest;
import it.orbita.product.dto.TranslationDto;
import it.orbita.product.dto.VariantRequest;
import it.orbita.product.entity.AttributeValue;
import it.orbita.product.entity.Brand;
import it.orbita.product.entity.Product;
import it.orbita.product.entity.ProductAttribute;
import it.orbita.product.entity.ProductVariant;
import it.orbita.product.exception.ProductErrorCode;
import it.orbita.product.model.ProductStatus;
import it.orbita.product.model.ProductType;
import it.orbita.product.service.BrandService;
import it.orbita.product.service.ProductAttributeService;
import it.orbita.product.service.ProductCategoryService;
import it.orbita.product.service.ProductImportService;
import it.orbita.product.service.ProductService;
import it.orbita.product.util.CsvParser;
import it.orbita.product.util.Decimals;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.util.Strings;

/**
 * Import CSV eseguito con le stesse regole del back office: ogni riga passa dai service del
 * catalogo. Tutto avviene in una transazione che viene annullata in anteprima o se una riga ha un
 * errore, cosi' l'anteprima mostra esattamente cio' che l'import farebbe.
 *
 * <p>Colonne: {@code codice_prodotto}, {@code codice_variante}, {@code prezzo}, {@code aliquota_iva}
 * obbligatorie; {@code tipo} (FISICO/VIRTUALE), {@code marchio}, {@code stato} (BOZZA/PUBBLICATO),
 * {@code categorie} (percorsi separati da |, livelli da &gt;), {@code attributi} (es.
 * Taglia=M|Colore=Rosso), {@code barcode}, {@code titolo_xx} e {@code descrizione_xx} per lingua.
 */
@Service
class ProductImportServiceImpl implements ProductImportService {

    static final int MAX_ROWS = 5000;
    private static final List<String> REQUIRED =
            List.of("codice_prodotto", "codice_variante", "prezzo", "aliquota_iva");
    private static final String TITLE = "titolo_";
    private static final String DESCRIPTION = "descrizione_";
    private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");

    private final TransactionTemplate transactions;
    private final ProductService productService;
    private final BrandService brandService;
    private final ProductAttributeService attributeService;
    private final ProductCategoryService categoryService;
    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final BrandRepository brands;
    private final ProductAttributeRepository attributes;
    private final AttributeValueRepository values;

    ProductImportServiceImpl(
            PlatformTransactionManager transactionManager,
            ProductService productService,
            BrandService brandService,
            ProductAttributeService attributeService,
            ProductCategoryService categoryService,
            ProductRepository products,
            ProductVariantRepository variants,
            BrandRepository brands,
            ProductAttributeRepository attributes,
            AttributeValueRepository values) {
        this.transactions = new TransactionTemplate(transactionManager);
        this.productService = productService;
        this.brandService = brandService;
        this.attributeService = attributeService;
        this.categoryService = categoryService;
        this.products = products;
        this.variants = variants;
        this.brands = brands;
        this.attributes = attributes;
        this.values = values;
    }

    @Override
    public ImportReportResponse preview(byte[] csv) {
        return run(csv, false);
    }

    @Override
    public ImportReportResponse apply(byte[] csv) {
        return run(csv, true);
    }

    private ImportReportResponse run(byte[] csv, boolean commit) {
        List<Row> rows = read(csv);
        return Objects.requireNonNull(transactions.execute(status -> {
            Run run = new Run();
            for (List<Row> group : groupByProduct(rows)) {
                run.importProduct(group);
            }
            boolean applied = commit && run.errors.isEmpty();
            if (!applied) {
                status.setRollbackOnly();
            }
            return run.report(applied, rows.size());
        }));
    }

    // --- lettura ------------------------------------------------------------------------------

    /** Riga di dati con il suo numero nel file (l'intestazione e' la riga 1). */
    private record Row(int number, Map<String, String> cells) {

        @Nullable
        String get(String column) {
            return Strings.trimToNull(cells.get(column));
        }
    }

    private static List<Row> read(byte[] csv) {
        List<List<String>> lines;
        try {
            lines = CsvParser.parse(decode(csv));
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleException(ProductErrorCode.INVALID_CSV, e.getMessage());
        }
        if (lines.isEmpty()) {
            throw new BusinessRuleException(ProductErrorCode.INVALID_CSV, "Il file e' vuoto");
        }
        List<String> header = lines.getFirst().stream()
                .map(name -> name.trim().toLowerCase(Locale.ROOT))
                .toList();
        List<String> missing =
                REQUIRED.stream().filter(c -> !header.contains(c)).toList();
        if (!missing.isEmpty()) {
            throw new BusinessRuleException(
                    ProductErrorCode.INVALID_CSV, "Mancano le colonne obbligatorie: " + String.join(", ", missing));
        }
        if (lines.size() - 1 > MAX_ROWS) {
            throw new BusinessRuleException(ProductErrorCode.INVALID_CSV, "Al massimo " + MAX_ROWS + " righe per file");
        }
        List<Row> rows = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            Map<String, String> cells = new HashMap<>();
            List<String> line = lines.get(i);
            for (int c = 0; c < header.size() && c < line.size(); c++) {
                cells.put(header.get(c), line.get(c));
            }
            rows.add(new Row(i + 1, cells));
        }
        return rows;
    }

    /** UTF-8 se valido, altrimenti la codifica di Excel su Windows. */
    private static String decode(byte[] csv) {
        try {
            return StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(csv))
                    .toString();
        } catch (CharacterCodingException e) {
            return new String(csv, WINDOWS_1252);
        }
    }

    private static List<List<Row>> groupByProduct(List<Row> rows) {
        Map<String, List<Row>> groups = new LinkedHashMap<>();
        for (Row row : rows) {
            // Una riga senza codice prodotto resta da sola, cosi' ognuna riceve il suo errore.
            String key = Optional.ofNullable(row.get("codice_prodotto"))
                    .map(code -> code.toLowerCase(Locale.ROOT))
                    .orElse("\u0000" + groups.size());
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(row);
        }
        return List.copyOf(groups.values());
    }

    // --- esecuzione ---------------------------------------------------------------------------

    /** Stato di un import: contatori ed errori, cache di marchi, attributi e categorie. */
    private final class Run {

        private final List<ImportRowError> errors = new ArrayList<>();
        private final Set<String> brandsCreated = new LinkedHashSet<>();
        private final Set<String> valuesCreated = new LinkedHashSet<>();
        private final Set<String> categoriesCreated = new LinkedHashSet<>();
        private final Map<String, UUID> categoryByPath = new HashMap<>();
        private int productsCreated;
        private int productsUpdated;
        private int variantsCreated;
        private int variantsUpdated;

        Run() {
            for (ProductCategoryResponse category : categoryService.list()) {
                categoryByPath.put(category.path().toLowerCase(Locale.ROOT), category.id());
            }
        }

        void importProduct(List<Row> group) {
            Row first = group.getFirst();
            ProductResponse product;
            try {
                product = saveProduct(first.get("codice_prodotto"), group);
            } catch (OrbitaException | IllegalArgumentException e) {
                errors.add(new ImportRowError(first.number(), e.getMessage()));
                return;
            }
            for (Row row : group) {
                try {
                    saveVariant(product, row);
                } catch (OrbitaException | IllegalArgumentException e) {
                    errors.add(new ImportRowError(row.number(), e.getMessage()));
                }
            }
            String status = first.get("stato");
            if (status != null) {
                try {
                    productService.changeStatus(product.id(), new ProductStatusRequest(status(status)));
                } catch (OrbitaException | IllegalArgumentException e) {
                    errors.add(new ImportRowError(first.number(), e.getMessage()));
                }
            }
        }

        private ProductResponse saveProduct(@Nullable String code, List<Row> group) {
            if (code == null) {
                throw new IllegalArgumentException("Manca il codice del prodotto");
            }
            Row first = group.getFirst();
            Optional<Product> existing = products.findByCodeIgnoreCase(code);
            ProductType type = first.get("tipo") == null
                    ? existing.map(Product::getType).orElse(ProductType.PHYSICAL)
                    : type(first.get("tipo"));
            UUID brandId = first.get("marchio") == null
                    ? existing.map(Product::getBrandId).orElse(null)
                    : brand(first.get("marchio"));
            BigDecimal vat = Decimals.parse(required(first, "aliquota_iva", "l'aliquota IVA"));
            Set<UUID> categoryIds = first.get("categorie") == null
                    ? existing.map(Product::getCategoryIds).orElse(Set.of())
                    : categories(first.get("categorie"));
            Map<String, TranslationDto> translations = new LinkedHashMap<>();
            existing.ifPresent(p -> p.getTranslations()
                    .forEach(t -> translations.put(
                            t.getLanguage(), new TranslationDto(t.getLanguage(), t.getTitle(), t.getDescription()))));
            // Una descrizione vuota nel file non cancella quella gia' salvata.
            translationsOf(group)
                    .forEach((language, t) -> translations.merge(
                            language,
                            t,
                            (old, fresh) -> fresh.description() == null
                                    ? new TranslationDto(language, fresh.title(), old.description())
                                    : fresh));
            ProductRequest request = new ProductRequest(
                    code,
                    type,
                    brandId,
                    vat,
                    existing.map(Product::getDeliveryExtension).orElse(null),
                    categoryIds,
                    List.copyOf(translations.values()),
                    null,
                    null);
            if (existing.isPresent()) {
                productsUpdated++;
                return productService.update(existing.get().getId(), request);
            }
            productsCreated++;
            return productService.create(request);
        }

        private void saveVariant(ProductResponse product, Row row) {
            String code = row.get("codice_variante");
            if (code == null) {
                throw new IllegalArgumentException("Manca il codice della variante");
            }
            BigDecimal price = Decimals.parse(required(row, "prezzo", "il prezzo"));
            Set<UUID> valueIds = attributeValues(row.get("attributi"));
            Optional<ProductVariant> existing = variants.findByBrandAndCode(product.brandId(), code);
            if (existing.isPresent()) {
                if (!existing.get().getProductId().equals(product.id())) {
                    throw new IllegalArgumentException(
                            "Il codice variante " + code + " appartiene a un altro prodotto");
                }
                if (!valueIds.isEmpty() && !existing.get().getValueIds().equals(valueIds)) {
                    throw new IllegalArgumentException("La variante " + code + " esiste gia' con altri attributi");
                }
                productService.updateVariant(
                        product.id(),
                        existing.get().getId(),
                        new VariantRequest(
                                code,
                                row.get("barcode"),
                                price,
                                true,
                                existing.get().getWeightGrams()));
                variantsUpdated++;
            } else {
                productService.addVariant(
                        product.id(), new NewVariantRequest(code, row.get("barcode"), price, valueIds, null));
                variantsCreated++;
            }
        }

        private Map<String, TranslationDto> translationsOf(List<Row> group) {
            Map<String, TranslationDto> found = new LinkedHashMap<>();
            for (Row row : group) {
                row.cells().keySet().stream()
                        .filter(column -> column.startsWith(TITLE))
                        .sorted()
                        .forEach(column -> {
                            String language = column.substring(TITLE.length());
                            String title = row.get(column);
                            if (title != null && !found.containsKey(language)) {
                                found.put(
                                        language, new TranslationDto(language, title, row.get(DESCRIPTION + language)));
                            }
                        });
            }
            return found;
        }

        private UUID brand(String name) {
            return brands.findByNameIgnoreCase(name).map(Brand::getId).orElseGet(() -> {
                brandsCreated.add(name);
                return brandService.create(new BrandRequest(name)).id();
            });
        }

        /** "Taglia=M|Colore=Rosso": attributi e valori mancanti vengono creati. */
        private Set<UUID> attributeValues(@Nullable String text) {
            if (text == null) {
                return Set.of();
            }
            Set<UUID> ids = new HashSet<>();
            for (String pair : text.split("\\|")) {
                String[] parts = pair.split("=", 2);
                String name = parts.length == 2 ? Strings.trimToNull(parts[0]) : null;
                String value = parts.length == 2 ? Strings.trimToNull(parts[1]) : null;
                if (name == null || value == null) {
                    throw new IllegalArgumentException(
                            "Attributo non valido: \"" + pair.trim() + "\" (atteso Nome=Valore)");
                }
                UUID attributeId = attributes
                        .findByNameIgnoreCase(name)
                        .map(ProductAttribute::getId)
                        .orElseGet(() -> attributeService
                                .create(new ProductAttributeRequest(name, (int) attributes.count()))
                                .id());
                UUID valueId = values.findByAttributeIdAndValueIgnoreCase(attributeId, value)
                        .map(AttributeValue::getId)
                        .orElseGet(() -> {
                            valuesCreated.add(name + "=" + value);
                            return attributeService
                                    .addValue(attributeId, new AttributeValueRequest(value, 0))
                                    .id();
                        });
                ids.add(valueId);
            }
            return ids;
        }

        /** "Abbigliamento > T-shirt|Saldi": ogni livello mancante viene creato. */
        private Set<UUID> categories(String text) {
            Set<UUID> ids = new LinkedHashSet<>();
            for (String path : text.split("\\|")) {
                UUID parentId = null;
                StringBuilder walked = new StringBuilder();
                for (String level : path.split(">")) {
                    String name = Strings.trimToNull(level);
                    if (name == null) {
                        continue;
                    }
                    if (!walked.isEmpty()) {
                        walked.append(ProductCategoryServiceImpl.PATH_SEPARATOR);
                    }
                    walked.append(name);
                    String key = walked.toString().toLowerCase(Locale.ROOT);
                    UUID id = categoryByPath.get(key);
                    if (id == null) {
                        id = categoryService
                                .create(new ProductCategoryRequest(name, parentId, 0))
                                .id();
                        categoryByPath.put(key, id);
                        categoriesCreated.add(walked.toString());
                    }
                    parentId = id;
                }
                if (parentId != null) {
                    ids.add(parentId);
                }
            }
            return ids;
        }

        ImportReportResponse report(boolean applied, int rowCount) {
            return new ImportReportResponse(
                    applied,
                    rowCount,
                    productsCreated,
                    productsUpdated,
                    variantsCreated,
                    variantsUpdated,
                    List.copyOf(brandsCreated),
                    List.copyOf(valuesCreated),
                    List.copyOf(categoriesCreated),
                    List.copyOf(errors));
        }
    }

    private static String required(Row row, String column, String label) {
        String value = row.get(column);
        if (value == null) {
            throw new IllegalArgumentException("Manca " + label);
        }
        return value;
    }

    private static ProductType type(String text) {
        return switch (text.trim().toUpperCase(Locale.ROOT)) {
            case "FISICO", "PHYSICAL" -> ProductType.PHYSICAL;
            case "VIRTUALE", "DIGITALE", "VIRTUAL" -> ProductType.VIRTUAL;
            default -> throw new IllegalArgumentException("Tipo non valido: " + text + " (FISICO o VIRTUALE)");
        };
    }

    private static ProductStatus status(String text) {
        return switch (text.trim().toUpperCase(Locale.ROOT)) {
            case "BOZZA", "DRAFT" -> ProductStatus.DRAFT;
            case "PUBBLICATO", "PUBLISHED" -> ProductStatus.PUBLISHED;
            default -> throw new IllegalArgumentException("Stato non valido: " + text + " (BOZZA o PUBBLICATO)");
        };
    }
}
