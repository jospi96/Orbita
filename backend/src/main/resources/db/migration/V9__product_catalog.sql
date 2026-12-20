-- E-commerce E1: catalogo prodotti. Le foreign key restano dentro il modulo; tenant_id e' logico.

create table product_brand (
    id         uuid primary key,
    tenant_id  uuid                     not null,
    name       varchar(100)             not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0,
    constraint uq_product_brand_name unique (tenant_id, name)
);

create table product_attribute (
    id         uuid primary key,
    tenant_id  uuid                     not null,
    name       varchar(100)             not null,
    sort_order integer                  not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0,
    constraint uq_product_attribute_name unique (tenant_id, name)
);

create table product_attribute_value (
    id           uuid primary key,
    tenant_id    uuid                     not null,
    attribute_id uuid                     not null references product_attribute (id),
    value_text   varchar(100)             not null,
    sort_order   integer                  not null,
    created_at   timestamp with time zone not null,
    updated_at   timestamp with time zone,
    created_by   varchar(100),
    updated_by   varchar(100),
    version      bigint                   not null default 0,
    constraint uq_product_attribute_value unique (attribute_id, value_text)
);

create table product_category (
    id         uuid primary key,
    tenant_id  uuid                     not null,
    name       varchar(100)             not null,
    parent_id  uuid references product_category (id),
    sort_order integer                  not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);

create table catalog_settings (
    id               uuid primary key,
    tenant_id        uuid                     not null unique,
    default_language varchar(2)               not null,
    created_at       timestamp with time zone not null,
    updated_at       timestamp with time zone,
    created_by       varchar(100),
    updated_by       varchar(100),
    version          bigint                   not null default 0
);

create table catalog_language (
    catalog_settings_id uuid       not null references catalog_settings (id) on delete cascade,
    position            integer    not null,
    language            varchar(2) not null,
    primary key (catalog_settings_id, position)
);

create table product (
    id                 uuid primary key,
    tenant_id          uuid                     not null,
    code               varchar(64)              not null,
    type               varchar(20)              not null,
    status             varchar(20)              not null,
    brand_id           uuid references product_brand (id),
    vat_rate           numeric(5, 2)            not null,
    delivery_extension varchar(100),
    created_at         timestamp with time zone not null,
    updated_at         timestamp with time zone,
    created_by         varchar(100),
    updated_by         varchar(100),
    version            bigint                   not null default 0,
    constraint uq_product_code unique (tenant_id, code)
);

create table product_translation (
    product_id  uuid         not null references product (id) on delete cascade,
    language    varchar(2)   not null,
    title       varchar(200) not null,
    description varchar(10000),
    primary key (product_id, language)
);

create table product_attribute_link (
    product_id   uuid    not null references product (id) on delete cascade,
    position     integer not null,
    attribute_id uuid    not null references product_attribute (id),
    primary key (product_id, position)
);

create table product_category_link (
    product_id  uuid not null references product (id) on delete cascade,
    category_id uuid not null references product_category (id),
    primary key (product_id, category_id)
);

create table product_variant (
    id         uuid primary key,
    tenant_id  uuid                     not null,
    product_id uuid                     not null references product (id),
    brand_id   uuid references product_brand (id),
    code       varchar(64)              not null,
    barcode    varchar(64),
    price      numeric(12, 2)           not null,
    active     boolean                  not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0,
    -- Codice univoco per marchio; per le varianti senza marchio vale l'indice parziale (PostgreSQL).
    constraint uq_product_variant_brand_code unique (tenant_id, brand_id, code)
);

create index ix_product_variant_product on product_variant (product_id);

create table product_variant_value (
    variant_id         uuid not null references product_variant (id) on delete cascade,
    attribute_value_id uuid not null references product_attribute_value (id),
    primary key (variant_id, attribute_value_id)
);
