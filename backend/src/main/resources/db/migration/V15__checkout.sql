-- E-commerce E5: checkout, ordini, spedizioni e punti di ritiro. tenant_id e i riferimenti ad altri moduli sono logici.

-- Catalogo: peso per calcolare le spedizioni.
alter table product_variant add column weight_grams integer;

-- Carrello: prenotazione della merce aperta dal checkout.
alter table shop_cart add column reservation_id uuid;

create table shop_settings (
    id            uuid primary key,
    tenant_id     uuid                     not null,
    order_counter bigint                   not null,
    created_at    timestamp with time zone not null,
    updated_at    timestamp with time zone,
    created_by    varchar(100),
    updated_by    varchar(100),
    version       bigint                   not null default 0,
    constraint uq_shop_settings_tenant unique (tenant_id)
);

-- Zone di spedizione: gruppi di paesi, ognuno con le sue tariffe.
create table shop_shipping_zone (
    id                  uuid primary key,
    tenant_id           uuid                     not null,
    name                varchar(100)             not null,
    position            integer                  not null,
    all_other_countries boolean                  not null,
    active              boolean                  not null,
    created_at          timestamp with time zone not null,
    updated_at          timestamp with time zone,
    created_by          varchar(100),
    updated_by          varchar(100),
    version             bigint                   not null default 0,
    constraint uq_shop_shipping_zone_name unique (tenant_id, name)
);

create table shop_shipping_zone_country (
    zone_id uuid       not null references shop_shipping_zone (id) on delete cascade,
    country varchar(2) not null,
    primary key (zone_id, country)
);

create table shop_shipping_rate (
    id         uuid primary key,
    tenant_id  uuid                     not null,
    zone_id    uuid                     not null references shop_shipping_zone (id) on delete cascade,
    name       varchar(100)             not null,
    basis      varchar(20)              not null,
    min_value  numeric(12, 2),
    max_value  numeric(12, 2),
    price      numeric(12, 2)           not null,
    free_above numeric(12, 2),
    position   integer                  not null,
    active     boolean                  not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);

create index ix_shop_shipping_rate_zone on shop_shipping_rate (zone_id);

-- Punti di ritiro: un magazzino dell'azienda dove il cliente passa a prendere l'ordine.
create table shop_pickup_point (
    id            uuid primary key,
    tenant_id     uuid                     not null,
    warehouse_id  uuid                     not null,
    name          varchar(100)             not null,
    address       varchar(300)             not null,
    opening_hours varchar(500),
    fee           numeric(12, 2)           not null,
    position      integer                  not null,
    active        boolean                  not null,
    created_at    timestamp with time zone not null,
    updated_at    timestamp with time zone,
    created_by    varchar(100),
    updated_by    varchar(100),
    version       bigint                   not null default 0,
    constraint uq_shop_pickup_point_name unique (tenant_id, name)
);

-- Ordini: copia di prezzi, indirizzi e dati di fatturazione al momento dell'acquisto.
create table shop_order (
    id                 uuid primary key,
    tenant_id          uuid                     not null,
    number             varchar(20)              not null,
    token              varchar(64)              not null,
    storefront_id      uuid                     not null,
    status             varchar(30)              not null,
    currency           varchar(3)               not null,
    language           varchar(2)               not null,
    placed_at          timestamp with time zone not null,
    email              varchar(200)             not null,
    first_name         varchar(100)             not null,
    last_name          varchar(100)             not null,
    phone              varchar(50),
    customer_note      varchar(1000),
    delivery_method    varchar(20)              not null,
    ship_line          varchar(300),
    ship_postal_code   varchar(20),
    ship_city          varchar(100),
    ship_province      varchar(50),
    ship_country       varchar(2),
    shipping_rate_name varchar(100),
    pickup_point_id    uuid,
    pickup_point_name  varchar(100),
    shipments          integer                  not null,
    payment_method     varchar(60)              not null,
    payment_due_at     timestamp with time zone,
    paid_at            timestamp with time zone,
    cancelled_at       timestamp with time zone,
    subtotal           numeric(12, 2)           not null,
    shipping_total     numeric(12, 2)           not null,
    payment_fee        numeric(12, 2)           not null,
    total              numeric(12, 2)           not null,
    vat_total          numeric(12, 2)           not null,
    total_eur          numeric(12, 2)           not null,
    invoice_requested  boolean                  not null,
    bill_name          varchar(200),
    bill_tax_code      varchar(20),
    bill_vat_id        varchar(30),
    bill_sdi_code      varchar(7),
    bill_pec           varchar(200),
    bill_line          varchar(300),
    bill_postal_code   varchar(20),
    bill_city          varchar(100),
    bill_province      varchar(50),
    bill_country       varchar(2),
    reservation_id     uuid,
    created_at         timestamp with time zone not null,
    updated_at         timestamp with time zone,
    created_by         varchar(100),
    updated_by         varchar(100),
    version            bigint                   not null default 0,
    constraint uq_shop_order_number unique (tenant_id, number),
    constraint uq_shop_order_token unique (token)
);

create index ix_shop_order_status on shop_order (status, payment_due_at);

create table shop_order_line (
    order_id     uuid           not null references shop_order (id) on delete cascade,
    position     integer        not null,
    variant_id   uuid           not null,
    product_code varchar(64)    not null,
    variant_code varchar(64)    not null,
    title        varchar(200)   not null,
    label        varchar(200),
    quantity     integer        not null,
    unit_price   numeric(12, 2) not null,
    line_total   numeric(12, 2) not null,
    vat_rate     numeric(5, 2)  not null,
    primary key (order_id, position)
);

-- Istruzioni di pagamento mostrate al cliente (es. IBAN e causale del bonifico), copiate all'ordine.
create table shop_order_payment_info (
    order_id   uuid          not null references shop_order (id) on delete cascade,
    info_key   varchar(50)   not null,
    info_value varchar(500)  not null,
    primary key (order_id, info_key)
);
