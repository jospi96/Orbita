-- E-commerce E8: preventivi con link di acquisto e articoli da ordinare fuori catalogo.

create table shop_quote (
    id                   uuid primary key,
    tenant_id            uuid                     not null,
    number               varchar(20)              not null,
    token                varchar(64)              not null unique,
    storefront_id        uuid                     not null,
    language             varchar(2)               not null,
    currency             varchar(3)               not null,
    email                varchar(200)             not null,
    first_name           varchar(100)             not null,
    last_name            varchar(100)             not null,
    phone                varchar(50),
    valid_until          date                     not null,
    payment_mode         varchar(20)              not null,
    customer_message     varchar(2000),
    internal_note        varchar(2000),
    status               varchar(20)              not null,
    revision             integer                  not null,
    issued_at            timestamp with time zone not null,
    sent_at              timestamp with time zone,
    accepted_at          timestamp with time zone,
    extension_asked_at   timestamp with time zone,
    extension_note       varchar(1000),
    order_id             uuid,
    order_number         varchar(20),
    created_at           timestamp with time zone not null,
    updated_at           timestamp with time zone,
    created_by           varchar(100),
    updated_by           varchar(100),
    version              bigint                   not null default 0,
    constraint uq_shop_quote_number unique (tenant_id, number)
);

create index ix_shop_quote_status on shop_quote (tenant_id, status, issued_at);

-- Senza variante la riga e' libera: un articolo che non e' in magazzino.
create table shop_quote_line (
    quote_id         uuid           not null references shop_quote (id) on delete cascade,
    position         integer        not null,
    variant_id       uuid,
    product_code     varchar(64)    not null,
    variant_code     varchar(64)    not null,
    title            varchar(200)   not null,
    label            varchar(200),
    quantity         integer        not null,
    list_price       numeric(12, 2) not null,
    discount_percent numeric(5, 2)  not null,
    shipping         numeric(12, 2) not null,
    vat_rate         numeric(5, 2)  not null,
    physical         boolean        not null,
    to_order         boolean        not null,
    unit_cost        numeric(12, 4),
    primary key (quote_id, position)
);

alter table shop_settings add column quote_counter bigint not null default 0;
alter table shop_settings add column quote_valid_days integer not null default 30;
alter table shop_settings add column quote_payment_mode varchar(20) not null default 'PAY_NOW';

alter table shop_order add column channel varchar(20) not null default 'SHOP';
alter table shop_order add column quote_id uuid;
alter table shop_order_line alter column variant_id drop not null;
alter table shop_order_line add column to_order boolean not null default false;
alter table shop_order_line add column unit_cost numeric(12, 4);
alter table shop_return_line alter column variant_id drop not null;

-- Articoli venduti che non sono in magazzino e vanno ordinati apposta.
create table inventory_special_order (
    id          uuid primary key,
    tenant_id   uuid                     not null,
    reference   varchar(100)             not null,
    code        varchar(64),
    description varchar(500)             not null,
    quantity    integer                  not null,
    unit_cost   numeric(12, 4),
    status      varchar(20)              not null,
    asked_at    timestamp with time zone not null,
    ordered_at  timestamp with time zone,
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint                   not null default 0
);

create index ix_inventory_special_order_reference on inventory_special_order (tenant_id, reference);
