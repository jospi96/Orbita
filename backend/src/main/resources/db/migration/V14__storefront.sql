-- E-commerce E4: vetrina e carrello. Le foreign key restano dentro il modulo; tenant_id e' logico.

-- Catalogo: immagini, prezzi fissi per valuta e nomi delle categorie per lingua.
create table product_image (
    id         uuid primary key,
    tenant_id  uuid                     not null,
    product_id uuid                     not null references product (id),
    variant_id uuid references product_variant (id),
    media_id   uuid                     not null,
    position   integer                  not null,
    alt        varchar(200),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);

create index ix_product_image_product on product_image (product_id);

create table product_variant_price (
    variant_id uuid           not null references product_variant (id) on delete cascade,
    currency   varchar(3)     not null,
    price      numeric(12, 2) not null,
    primary key (variant_id, currency)
);

create table product_category_translation (
    category_id uuid         not null references product_category (id) on delete cascade,
    language    varchar(2)   not null,
    name        varchar(100) not null,
    primary key (category_id, language)
);

-- Insegne: un'azienda puo' avere piu' negozi online, ognuno con i suoi domini.
create table shop_storefront (
    id               uuid primary key,
    tenant_id        uuid                     not null,
    name             varchar(100)             not null,
    active           boolean                  not null,
    base_path        varchar(50)              not null,
    default_language varchar(2)               not null,
    default_currency varchar(3)               not null,
    company_name     varchar(200),
    vat_id           varchar(30),
    address          varchar(300),
    email            varchar(200),
    phone            varchar(50),
    footer_text      varchar(1000),
    created_at       timestamp with time zone not null,
    updated_at       timestamp with time zone,
    created_by       varchar(100),
    updated_by       varchar(100),
    version          bigint                   not null default 0,
    constraint uq_shop_storefront_name unique (tenant_id, name)
);

create table shop_storefront_language (
    storefront_id uuid       not null references shop_storefront (id) on delete cascade,
    position      integer    not null,
    language      varchar(2) not null,
    primary key (storefront_id, position)
);

create table shop_storefront_currency (
    storefront_id uuid       not null references shop_storefront (id) on delete cascade,
    position      integer    not null,
    currency      varchar(3) not null,
    primary key (storefront_id, position)
);

create table shop_domain (
    id            uuid primary key,
    tenant_id     uuid                     not null,
    storefront_id uuid                     not null references shop_storefront (id),
    domain        varchar(253)             not null,
    created_at    timestamp with time zone not null,
    updated_at    timestamp with time zone,
    created_by    varchar(100),
    updated_by    varchar(100),
    version       bigint                   not null default 0,
    -- Un dominio appartiene a una sola insegna di una sola azienda.
    constraint uq_shop_domain unique (domain)
);

create table shop_menu_item (
    id            uuid primary key,
    tenant_id     uuid                     not null,
    storefront_id uuid                     not null references shop_storefront (id),
    parent_id     uuid references shop_menu_item (id),
    position      integer                  not null,
    type          varchar(20)              not null,
    target_id     uuid,
    url           varchar(500),
    created_at    timestamp with time zone not null,
    updated_at    timestamp with time zone,
    created_by    varchar(100),
    updated_by    varchar(100),
    version       bigint                   not null default 0
);

create table shop_menu_label (
    menu_item_id uuid         not null references shop_menu_item (id) on delete cascade,
    language     varchar(2)   not null,
    label        varchar(100) not null,
    primary key (menu_item_id, language)
);

create table shop_testimonial (
    id            uuid primary key,
    tenant_id     uuid                     not null,
    storefront_id uuid                     not null references shop_storefront (id),
    author        varchar(100)             not null,
    role          varchar(100),
    body          varchar(2000)            not null,
    rating        integer,
    language      varchar(2),
    position      integer                  not null,
    active        boolean                  not null,
    created_at    timestamp with time zone not null,
    updated_at    timestamp with time zone,
    created_by    varchar(100),
    updated_by    varchar(100),
    version       bigint                   not null default 0
);

-- Cambi dall'euro, uguali per tutte le aziende.
create table shop_exchange_rate (
    id         uuid primary key,
    currency   varchar(3)               not null unique,
    rate       numeric(18, 8)           not null,
    rate_date  date                     not null,
    source     varchar(20)              not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);

create table shop_cart (
    id            uuid primary key,
    tenant_id     uuid                     not null,
    storefront_id uuid                     not null references shop_storefront (id),
    token         varchar(64)              not null unique,
    currency      varchar(3)               not null,
    language      varchar(2)               not null,
    expires_at    timestamp with time zone not null,
    created_at    timestamp with time zone not null,
    updated_at    timestamp with time zone,
    created_by    varchar(100),
    updated_by    varchar(100),
    version       bigint                   not null default 0
);

create table shop_cart_line (
    cart_id    uuid    not null references shop_cart (id) on delete cascade,
    variant_id uuid    not null,
    quantity   integer not null,
    primary key (cart_id, variant_id)
);
