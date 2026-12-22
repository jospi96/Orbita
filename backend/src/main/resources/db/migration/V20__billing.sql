-- E-commerce E7: modulo fatturazione. Ordini, rimborsi e insegne sono di altri moduli: solo il loro id.

create table billing_settings (
    id                   uuid primary key,
    tenant_id            uuid                     not null unique,
    seller_name          varchar(80)              not null,
    seller_vat_id        varchar(11)              not null,
    seller_tax_code      varchar(16),
    seller_regime        varchar(4)               not null,
    seller_line          varchar(60)              not null,
    seller_postal_code   varchar(5)               not null,
    seller_city          varchar(60)              not null,
    seller_province      varchar(2)               not null,
    seller_rea_office    varchar(2),
    seller_rea_number    varchar(20),
    receipts_enabled     boolean                  not null,
    auto_send            boolean                  not null,
    stamp_duty           boolean                  not null,
    zero_rate_nature     varchar(4)               not null,
    zero_rate_note       varchar(100),
    transmission_counter bigint                   not null,
    created_at           timestamp with time zone not null,
    updated_at           timestamp with time zone,
    created_by           varchar(100),
    updated_by           varchar(100),
    version              bigint                   not null default 0
);

-- Sezionali: ogni serie numera un tipo di documento, per tutte le insegne o per una sola.
create table billing_series (
    id             uuid primary key,
    tenant_id      uuid                     not null,
    name           varchar(60)              not null,
    document_type  varchar(20)              not null,
    storefront_id  uuid,
    number_pattern varchar(20)              not null,
    yearly_reset   boolean                  not null,
    counter        bigint                   not null,
    counter_year   integer                  not null,
    created_at     timestamp with time zone not null,
    updated_at     timestamp with time zone,
    created_by     varchar(100),
    updated_by     varchar(100),
    version        bigint                   not null default 0,
    constraint uq_billing_series_pattern unique (tenant_id, number_pattern)
);

create table billing_document (
    id                    uuid primary key,
    tenant_id             uuid                     not null,
    source_key            varchar(60)              not null,
    document_type         varchar(20)              not null,
    series_id             uuid                     not null references billing_series (id),
    number                varchar(20)              not null,
    document_year         integer                  not null,
    issue_date            date                     not null,
    order_id              uuid                     not null,
    order_number          varchar(20)              not null,
    refund_id             uuid,
    related_document_id   uuid references billing_document (id),
    seller_name           varchar(80)              not null,
    seller_vat_id         varchar(11)              not null,
    seller_tax_code       varchar(16),
    seller_regime         varchar(4)               not null,
    seller_line           varchar(60)              not null,
    seller_postal_code    varchar(5)               not null,
    seller_city           varchar(60)              not null,
    seller_province       varchar(2)               not null,
    seller_rea_office     varchar(2),
    seller_rea_number     varchar(20),
    recipient_name        varchar(200)             not null,
    recipient_tax_code    varchar(20),
    recipient_vat_id      varchar(30),
    recipient_sdi_code    varchar(7),
    recipient_pec         varchar(200),
    recipient_line        varchar(300)             not null,
    recipient_postal_code varchar(20)              not null,
    recipient_city        varchar(100)             not null,
    recipient_province    varchar(50),
    recipient_country     varchar(2)               not null,
    payment_code          varchar(4)               not null,
    reason                varchar(200),
    taxable               numeric(12, 2)           not null,
    vat                   numeric(12, 2)           not null,
    total                 numeric(12, 2)           not null,
    stamp_duty            numeric(5, 2)            not null,
    sdi_status            varchar(20)              not null,
    sdi_provider          varchar(100),
    sdi_reference         varchar(200),
    sdi_message           varchar(1000),
    sdi_attempts          integer                  not null,
    sdi_next_at           timestamp with time zone,
    sent_at               timestamp with time zone,
    outcome_at            timestamp with time zone,
    file_name             varchar(60)              not null,
    transmitter_id        varchar(28)              not null,
    xml                   text                     not null,
    created_at            timestamp with time zone not null,
    updated_at            timestamp with time zone,
    created_by            varchar(100),
    updated_by            varchar(100),
    version               bigint                   not null default 0,
    constraint uq_billing_document_source unique (tenant_id, source_key),
    constraint uq_billing_document_number unique (tenant_id, document_year, number)
);

create index ix_billing_document_order on billing_document (order_id);
create index ix_billing_document_sdi on billing_document (sdi_status, sdi_next_at);

create table billing_document_line (
    document_id uuid            not null references billing_document (id) on delete cascade,
    position    integer         not null,
    code        varchar(35),
    description varchar(1000)   not null,
    quantity    integer         not null,
    unit_price  numeric(20, 8)  not null,
    line_total  numeric(20, 8)  not null,
    rate        numeric(5, 2)   not null,
    primary key (document_id, position)
);

create table billing_document_vat (
    document_id uuid           not null references billing_document (id) on delete cascade,
    position    integer        not null,
    rate        numeric(5, 2)  not null,
    foreign_vat boolean        not null,
    nature      varchar(4),
    note        varchar(100),
    taxable     numeric(12, 2) not null,
    vat         numeric(12, 2) not null,
    primary key (document_id, position)
);

-- Registro dei corrispettivi: una riga per incasso senza fattura, negativa per i rimborsi.
create table billing_receipt (
    id           uuid primary key,
    tenant_id    uuid                     not null,
    source_key   varchar(60)              not null,
    kind         varchar(20)              not null,
    receipt_date date                     not null,
    order_id     uuid                     not null,
    order_number varchar(20)              not null,
    total        numeric(12, 2)           not null,
    created_at   timestamp with time zone not null,
    updated_at   timestamp with time zone,
    created_by   varchar(100),
    updated_by   varchar(100),
    version      bigint                   not null default 0,
    constraint uq_billing_receipt_source unique (tenant_id, source_key)
);

create index ix_billing_receipt_date on billing_receipt (tenant_id, receipt_date);
create index ix_billing_receipt_order on billing_receipt (order_id);

create table billing_receipt_vat (
    receipt_id  uuid           not null references billing_receipt (id) on delete cascade,
    position    integer        not null,
    rate        numeric(5, 2)  not null,
    foreign_vat boolean        not null,
    nature      varchar(4),
    note        varchar(100),
    taxable     numeric(12, 2) not null,
    vat         numeric(12, 2) not null,
    primary key (receipt_id, position)
);

-- Vendite e rimborsi che non si sono potuti registrare da soli (es. dati di fatturazione incompleti).
create table billing_issue (
    id           uuid primary key,
    tenant_id    uuid                     not null,
    source_key   varchar(60)              not null,
    order_id     uuid                     not null,
    order_number varchar(20)              not null,
    refund_id    uuid,
    message      varchar(1000)            not null,
    created_at   timestamp with time zone not null,
    updated_at   timestamp with time zone,
    created_by   varchar(100),
    updated_by   varchar(100),
    version      bigint                   not null default 0,
    constraint uq_billing_issue_source unique (tenant_id, source_key)
);
