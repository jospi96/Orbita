-- E-commerce E10: recensioni dei clienti, newsletter e recupero dei carrelli abbandonati.

-- =====================================================================
-- NEGOZIO - recensioni e contatto del carrello
-- =====================================================================
create table shop_review (
    id            uuid primary key,
    tenant_id     uuid not null,
    storefront_id uuid not null references shop_storefront (id),
    -- prodotto del catalogo (altro modulo: nessuna foreign key)
    product_id    uuid not null,
    product_code  varchar(64) not null,
    product_title varchar(200) not null,
    order_id      uuid not null references shop_order (id),
    order_number  varchar(20) not null,
    author        varchar(100) not null,
    email         varchar(254) not null,
    rating        integer not null check (rating between 1 and 5),
    title         varchar(150),
    body          varchar(2000),
    language      varchar(2) not null,
    status        varchar(20) not null,
    reply         varchar(2000),
    submitted_at  timestamp with time zone not null,
    published_at  timestamp with time zone,
    show_on_home  boolean not null default false,
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint not null default 0,
    constraint ux_shop_review_order_product unique (tenant_id, order_id, product_id)
);
create index ix_shop_review_product on shop_review (tenant_id, product_id, status);
create index ix_shop_review_status on shop_review (tenant_id, status, submitted_at);

alter table shop_settings add column reviews_enabled boolean not null default true;
alter table shop_settings add column reviews_moderated boolean not null default true;
-- Giorni dopo la consegna in cui invitare a recensire; nullo = nessun invito.
alter table shop_settings add column review_request_days integer;
alter table shop_order add column review_requested_at timestamp with time zone;

-- Email lasciata dall'ospite al checkout e permesso di ricordargli il carrello.
alter table shop_cart add column contact_email varchar(254);
alter table shop_cart add column contact_name varchar(100);
alter table shop_cart add column reminders_allowed boolean not null default false;
create index ix_shop_cart_expiry on shop_cart (tenant_id, expires_at);

-- =====================================================================
-- NOTIFICHE - email in HTML, cancellate dopo l'invio
-- =====================================================================
alter table notification alter column body set data type varchar(20000);
alter table notification add column html varchar(200000);
alter table notification add column unsubscribe_url varchar(500);
create index ix_notification_reference on notification (reference_id, status);

-- =====================================================================
-- MARKETING
-- =====================================================================
create table marketing_settings (
    id          uuid primary key,
    tenant_id   uuid not null unique,
    newsletter_enabled      boolean not null,
    cart_recovery_enabled   boolean not null,
    first_reminder_hours    integer not null,
    second_reminder_hours   integer,
    second_reminder_code    varchar(50),
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint not null default 0
);

create table marketing_contact (
    id          uuid primary key,
    tenant_id   uuid not null,
    -- insegna a cui il cliente ha dato il consenso (altro modulo: nessuna foreign key)
    storefront_id uuid not null,
    email       varchar(254) not null,
    first_name  varchar(100),
    language    varchar(2) not null,
    token       varchar(64) not null unique,
    newsletter  varchar(20) not null,
    source      varchar(20) not null,
    requested_at    timestamp with time zone,
    confirmed_at    timestamp with time zone,
    unsubscribed_at timestamp with time zone,
    cart_reminders_stopped boolean not null default false,
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint not null default 0,
    constraint ux_marketing_contact_email unique (tenant_id, storefront_id, email)
);
create index ix_marketing_contact_newsletter on marketing_contact (tenant_id, storefront_id, newsletter);

create table marketing_campaign (
    id          uuid primary key,
    tenant_id   uuid not null,
    storefront_id uuid not null,
    subject     varchar(150) not null,
    body        varchar(10000) not null,
    language    varchar(2),
    status      varchar(20) not null,
    scheduled_at timestamp with time zone,
    started_at  timestamp with time zone,
    sent_at     timestamp with time zone,
    -- ultimo iscritto a cui si e' scritto: il giro dopo riparte da qui
    last_contact_id uuid,
    recipients  integer not null default 0,
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint not null default 0
);
create index ix_marketing_campaign_due on marketing_campaign (status, scheduled_at);
create index ix_marketing_campaign_tenant on marketing_campaign (tenant_id);

create table marketing_campaign_product (
    campaign_id uuid not null references marketing_campaign (id) on delete cascade,
    position    integer not null,
    product_id  uuid not null,
    primary key (campaign_id, position)
);

create table marketing_cart_reminder (
    id          uuid primary key,
    tenant_id   uuid not null,
    storefront_id uuid not null,
    cart_id     uuid not null,
    -- ultima modifica del carrello: un carrello ripreso e lasciato di nuovo e' un altro abbandono
    cart_changed_at timestamp with time zone not null,
    step        integer not null,
    email       varchar(254) not null,
    cart_total  numeric(12, 2) not null,
    currency    varchar(3) not null,
    sent_at     timestamp with time zone not null,
    order_id    uuid,
    order_number varchar(20),
    -- totale in euro dell'ordine recuperato
    order_total numeric(12, 2),
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint not null default 0,
    constraint ux_marketing_cart_reminder unique (tenant_id, cart_id, cart_changed_at, step)
);
create index ix_marketing_cart_reminder_sent on marketing_cart_reminder (tenant_id, sent_at);
create index ix_marketing_cart_reminder_email on marketing_cart_reminder (tenant_id, email);
create index ix_marketing_cart_reminder_order on marketing_cart_reminder (tenant_id, order_id);
