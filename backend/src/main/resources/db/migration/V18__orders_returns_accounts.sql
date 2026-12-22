-- E-commerce E6: evasione degli ordini, stati dell'azienda, resi e rimborsi, account cliente, avvisi.

-- Regole di resi, account e avvisi, comuni a tutte le insegne dell'azienda.
alter table shop_settings add column returns_enabled boolean not null default true;
alter table shop_settings add column return_days integer not null default 14;
alter table shop_settings add column refund_shipping boolean not null default true;
alter table shop_settings add column return_instructions varchar(2000);
alter table shop_settings add column accounts_enabled boolean not null default true;
alter table shop_settings add column google_client_id varchar(200);
alter table shop_settings add column notify_email boolean not null default true;
alter table shop_settings add column notify_sms boolean not null default false;
alter table shop_settings add column notify_whatsapp boolean not null default false;
alter table shop_settings add column return_counter bigint not null default 0;

-- Stati dell'azienda: ognuno precisa uno stato base (es. "In produzione" dentro "In preparazione").
create table shop_order_status (
    id                  uuid primary key,
    tenant_id           uuid                     not null,
    name                varchar(60)              not null,
    base_status         varchar(30)              not null,
    color               varchar(7),
    visible_to_customer boolean                  not null,
    position            integer                  not null,
    active              boolean                  not null,
    created_at          timestamp with time zone not null,
    updated_at          timestamp with time zone,
    created_by          varchar(100),
    updated_by          varchar(100),
    version             bigint                   not null default 0,
    constraint uq_shop_order_status_name unique (tenant_id, name)
);

alter table shop_order add column custom_status_id uuid references shop_order_status (id);
alter table shop_order add column account_id uuid;
alter table shop_order add column shipped_at timestamp with time zone;
alter table shop_order add column ready_at timestamp with time zone;
alter table shop_order add column delivered_at timestamp with time zone;
alter table shop_order add column refunded_total numeric(12, 2) not null default 0;

create index ix_shop_order_account on shop_order (account_id);
create index ix_shop_order_email on shop_order (tenant_id, email);

-- Colli spediti, con il tracking del corriere.
create table shop_order_parcel (
    order_id        uuid                     not null references shop_order (id) on delete cascade,
    position        integer                  not null,
    carrier         varchar(100),
    tracking_number varchar(100),
    tracking_url    varchar(500),
    shipped_at      timestamp with time zone not null,
    primary key (order_id, position)
);

-- Storico dell'ordine per il back office: cambi di stato, rimborsi e note interne.
create table shop_order_history (
    order_id    uuid                     not null references shop_order (id) on delete cascade,
    position    integer                  not null,
    occurred_at timestamp with time zone not null,
    status      varchar(30)              not null,
    description varchar(1000)            not null,
    primary key (order_id, position)
);

create table shop_return (
    id            uuid primary key,
    tenant_id     uuid                     not null,
    number        varchar(20)              not null,
    order_id      uuid                     not null references shop_order (id) on delete cascade,
    status        varchar(20)              not null,
    reason        varchar(200)             not null,
    customer_note varchar(1000),
    company_note  varchar(1000),
    requested_at  timestamp with time zone not null,
    decided_at    timestamp with time zone,
    received_at   timestamp with time zone,
    refunded_at   timestamp with time zone,
    created_at    timestamp with time zone not null,
    updated_at    timestamp with time zone,
    created_by    varchar(100),
    updated_by    varchar(100),
    version       bigint                   not null default 0,
    constraint uq_shop_return_number unique (tenant_id, number)
);

create index ix_shop_return_order on shop_return (order_id);

create table shop_return_line (
    return_id        uuid    not null references shop_return (id) on delete cascade,
    position         integer not null,
    order_line       integer not null,
    variant_id       uuid    not null,
    quantity         integer not null,
    restock_quantity integer not null,
    primary key (return_id, position)
);

create table shop_refund (
    id                 uuid primary key,
    tenant_id          uuid                     not null,
    order_id           uuid                     not null references shop_order (id) on delete cascade,
    return_id          uuid references shop_return (id),
    amount             numeric(12, 2)           not null,
    reason             varchar(500),
    provider           varchar(60),
    provider_reference varchar(100),
    refunded_at        timestamp with time zone not null,
    created_at         timestamp with time zone not null,
    updated_at         timestamp with time zone,
    created_by         varchar(100),
    updated_by         varchar(100),
    version            bigint                   not null default 0
);

create index ix_shop_refund_order on shop_refund (order_id);

-- Account del cliente, separati dallo staff. Un'email vale una sola volta per azienda.
create table shop_account (
    id             uuid primary key,
    tenant_id      uuid                     not null,
    email          varchar(200)             not null,
    first_name     varchar(100)             not null,
    last_name      varchar(100)             not null,
    phone          varchar(50),
    password_hash  varchar(200),
    google_subject varchar(100),
    email_verified boolean                  not null,
    created_at     timestamp with time zone not null,
    updated_at     timestamp with time zone,
    created_by     varchar(100),
    updated_by     varchar(100),
    version        bigint                   not null default 0,
    constraint uq_shop_account_email unique (tenant_id, email),
    constraint uq_shop_account_google unique (tenant_id, google_subject)
);

-- Sessioni aperte e link una tantum (verifica email, nuova password): si salva solo l'hash del segreto.
create table shop_account_token (
    id         uuid primary key,
    tenant_id  uuid                     not null,
    account_id uuid                     not null references shop_account (id) on delete cascade,
    purpose    varchar(20)              not null,
    token_hash varchar(64)              not null,
    expires_at timestamp with time zone not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0,
    constraint uq_shop_account_token_hash unique (token_hash)
);

create index ix_shop_account_token_account on shop_account_token (account_id, purpose);

alter table shop_cart add column account_id uuid;
create index ix_shop_cart_account on shop_cart (account_id);

-- Notifiche: messaggi con destinatario e testo propri, per chi non e' nell'anagrafica clienti.
alter table notification alter column customer_id drop not null;
alter table notification add column reference_id uuid;
alter table notification add column recipient_name varchar(200);
alter table notification add column recipient_email varchar(254);
alter table notification add column recipient_phone varchar(50);
alter table notification add column subject varchar(200);
alter table notification add column body varchar(4000);

alter table platform_settings add column sms_enabled boolean not null default false;
