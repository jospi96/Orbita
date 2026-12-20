-- Le varianti senza marchio hanno codici univoci tra loro: l'unique (tenant_id, brand_id, code) non
-- li copre perche' brand_id e' nullo. Su H2 lo garantisce il service.
create unique index uq_product_variant_code_no_brand on product_variant (tenant_id, lower(code)) where brand_id is null;
