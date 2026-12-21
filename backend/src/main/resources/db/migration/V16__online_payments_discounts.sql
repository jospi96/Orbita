-- E-commerce E5 (seconda parte): pagamenti online e sconti.

alter table shop_order add column payment_reference varchar(100);
alter table shop_order add column discount_code varchar(50);
alter table shop_order add column discount_total numeric(12, 2) not null default 0;

create index ix_shop_order_payment_reference on shop_order (payment_method, payment_reference);
create index ix_shop_order_discount_code on shop_order (discount_code);

-- Codici sconto: percentuale, importo fisso (euro IVA inclusa) o spedizione gratuita.
create table shop_discount_code (
    id                    uuid primary key,
    tenant_id             uuid                     not null,
    code                  varchar(50)              not null,
    description           varchar(200),
    type                  varchar(20)              not null,
    amount                numeric(12, 2),
    min_subtotal          numeric(12, 2),
    starts_at             timestamp with time zone,
    ends_at               timestamp with time zone,
    max_uses              integer,
    max_uses_per_customer integer,
    active                boolean                  not null,
    created_at            timestamp with time zone not null,
    updated_at            timestamp with time zone,
    created_by            varchar(100),
    updated_by            varchar(100),
    version               bigint                   not null default 0,
    constraint uq_shop_discount_code unique (tenant_id, code)
);

-- Regole automatiche: sopra una spesa minima, oppure "compri N paghi M" su prodotti o categorie.
create table shop_discount_rule (
    id            uuid primary key,
    tenant_id     uuid                     not null,
    name          varchar(100)             not null,
    kind          varchar(20)              not null,
    type          varchar(20),
    amount        numeric(12, 2),
    min_subtotal  numeric(12, 2),
    buy_quantity  integer,
    pay_quantity  integer,
    starts_at     timestamp with time zone,
    ends_at       timestamp with time zone,
    position      integer                  not null,
    active        boolean                  not null,
    created_at    timestamp with time zone not null,
    updated_at    timestamp with time zone,
    created_by    varchar(100),
    updated_by    varchar(100),
    version       bigint                   not null default 0,
    constraint uq_shop_discount_rule_name unique (tenant_id, name)
);

create table shop_discount_rule_product (
    rule_id    uuid not null references shop_discount_rule (id) on delete cascade,
    product_id uuid not null,
    primary key (rule_id, product_id)
);

create table shop_discount_rule_category (
    rule_id     uuid not null references shop_discount_rule (id) on delete cascade,
    category_id uuid not null,
    primary key (rule_id, category_id)
);
