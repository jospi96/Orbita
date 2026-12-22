-- E11: API pubblica con chiavi, webhook, marketplace e cataloghi esterni.

create table integration_settings (
    id          uuid primary key,
    tenant_id   uuid not null,
    api_enabled boolean not null default false,
    webhooks_enabled boolean not null default false,
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint not null default 0,
    constraint ux_integration_settings_tenant unique (tenant_id)
);

-- La chiave intera non si salva: solo la sua impronta e l'inizio, per riconoscerla.
create table integration_api_key (
    id          uuid primary key,
    tenant_id   uuid not null,
    name        varchar(100) not null,
    prefix      varchar(20) not null,
    key_hash    varchar(64) not null,
    active      boolean not null,
    expires_at  timestamp with time zone,
    last_used_at timestamp with time zone,
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint not null default 0,
    constraint ux_integration_api_key_hash unique (key_hash)
);
create index ix_integration_api_key_tenant on integration_api_key (tenant_id);

create table integration_api_key_scope (
    api_key_id  uuid not null references integration_api_key (id) on delete cascade,
    scope       varchar(30) not null,
    primary key (api_key_id, scope)
);

create table integration_webhook (
    id          uuid primary key,
    tenant_id   uuid not null,
    url         varchar(500) not null,
    description varchar(200),
    -- serve in chiaro: firma ogni messaggio
    secret      varchar(80) not null,
    active      boolean not null,
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint not null default 0
);
create index ix_integration_webhook_tenant on integration_webhook (tenant_id);

create table integration_webhook_event (
    webhook_id  uuid not null references integration_webhook (id) on delete cascade,
    event       varchar(30) not null,
    primary key (webhook_id, event)
);

create table integration_webhook_delivery (
    id          uuid primary key,
    tenant_id   uuid not null,
    webhook_id  uuid not null references integration_webhook (id) on delete cascade,
    event       varchar(30) not null,
    body        varchar(500000) not null,
    status      varchar(20) not null,
    attempts    integer not null default 0,
    next_attempt_at timestamp with time zone,
    response_code integer,
    error       varchar(300),
    delivered_at timestamp with time zone,
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint not null default 0
);
create index ix_integration_delivery_due on integration_webhook_delivery (status, next_attempt_at);
create index ix_integration_delivery_webhook on integration_webhook_delivery (webhook_id, created_at);
create index ix_integration_delivery_created on integration_webhook_delivery (created_at);

-- Canale esterno (marketplace o catalogo). Le credenziali stanno nell'estensione.
create table marketplace_channel (
    id          uuid primary key,
    tenant_id   uuid not null,
    code        varchar(60) not null,
    storefront_id uuid,
    all_products boolean not null,
    -- pezzi tenuti da parte per non vendere due volte lo stesso
    stock_buffer integer not null default 0,
    feed_token  varchar(64) not null,
    feed_read_at timestamp with time zone,
    sync_requested boolean not null default false,
    last_sync_at timestamp with time zone,
    last_error  varchar(500),
    -- le vendite di prima dell'attivazione non toccano il magazzino
    sales_from  timestamp with time zone,
    sales_checked_at timestamp with time zone,
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint not null default 0,
    constraint ux_marketplace_channel unique (tenant_id, code),
    constraint ux_marketplace_channel_feed unique (feed_token)
);

create table marketplace_channel_product (
    channel_id  uuid not null references marketplace_channel (id) on delete cascade,
    product_id  uuid not null,
    primary key (channel_id, product_id)
);

create table marketplace_channel_category (
    channel_id  uuid not null references marketplace_channel (id) on delete cascade,
    category_id uuid not null,
    external_category varchar(200) not null,
    primary key (channel_id, category_id)
);

create table marketplace_listing (
    id          uuid primary key,
    tenant_id   uuid not null,
    channel_id  uuid not null references marketplace_channel (id) on delete cascade,
    variant_id  uuid not null,
    sku         varchar(40) not null,
    title       varchar(255) not null,
    status      varchar(20) not null,
    external_id varchar(100),
    external_offer_id varchar(100),
    quantity    integer,
    price       numeric(12, 2),
    -- impronta dei dati pubblicati: se non cambia non si manda di nuovo la scheda
    fingerprint varchar(64),
    error       varchar(500),
    synced_at   timestamp with time zone,
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint not null default 0,
    constraint ux_marketplace_listing_variant unique (channel_id, variant_id),
    constraint ux_marketplace_listing_sku unique (channel_id, sku)
);
create index ix_marketplace_listing_status on marketplace_listing (channel_id, status);

create table marketplace_sale (
    id          uuid primary key,
    tenant_id   uuid not null,
    channel_id  uuid not null references marketplace_channel (id) on delete cascade,
    order_id    varchar(100) not null,
    line_id     varchar(100) not null,
    sku         varchar(100) not null,
    variant_id  uuid,
    quantity    integer not null,
    ordered_at  timestamp with time zone not null,
    status      varchar(20) not null,
    reservation_id uuid,
    problem     varchar(300),
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint not null default 0,
    constraint ux_marketplace_sale_line unique (channel_id, order_id, line_id)
);
create index ix_marketplace_sale_ordered on marketplace_sale (channel_id, ordered_at);
