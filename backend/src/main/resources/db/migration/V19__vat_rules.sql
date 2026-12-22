-- E-commerce E7: regole IVA per paese e ripartizione dell'IVA su ordini e rimborsi.

-- Senza regole per un paese vale l'IVA italiana. country nullo = tutti gli altri paesi.
create table shop_vat_rule (
    id                 uuid primary key,
    tenant_id          uuid                     not null,
    country            varchar(2),
    consumer_treatment varchar(20)              not null,
    standard_rate      numeric(5, 2),
    reduced_rate       numeric(5, 2),
    consumer_nature    varchar(4),
    consumer_note      varchar(100),
    business_treatment varchar(20)              not null,
    business_nature    varchar(4),
    business_note      varchar(100),
    created_at         timestamp with time zone not null,
    updated_at         timestamp with time zone,
    created_by         varchar(100),
    updated_by         varchar(100),
    version            bigint                   not null default 0
);

create index ix_shop_vat_rule_tenant on shop_vat_rule (tenant_id);

-- Totale dell'ordine diviso per aliquota, nella valuta dell'ordine. Vuota per gli ordini precedenti.
create table shop_order_vat (
    order_id  uuid           not null references shop_order (id) on delete cascade,
    position  integer        not null,
    rate      numeric(5, 2)  not null,
    gross     numeric(12, 2) not null,
    vat       numeric(12, 2) not null,
    treatment varchar(20)    not null,
    nature    varchar(4),
    note      varchar(100),
    primary key (order_id, position)
);

-- Stessa divisione per ogni rimborso.
create table shop_refund_vat (
    refund_id uuid           not null references shop_refund (id) on delete cascade,
    position  integer        not null,
    rate      numeric(5, 2)  not null,
    gross     numeric(12, 2) not null,
    vat       numeric(12, 2) not null,
    treatment varchar(20)    not null,
    nature    varchar(4),
    note      varchar(100),
    primary key (refund_id, position)
);
