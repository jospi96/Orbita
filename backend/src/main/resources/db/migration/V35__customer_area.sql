-- Area cliente: annullo dell'ordine da parte del cliente, appuntamenti dell'account, richieste di assistenza.

-- Minuti dall'acquisto entro cui il cliente annulla da solo un ordine non spedito; zero = mai.
alter table shop_settings add column customer_cancel_minutes integer default 60 not null;

-- Account con cui il cliente ha prenotato; nullo per l'ospite e per gli appuntamenti presi dal salone.
alter table appointment add column account_id uuid;
create index ix_appointment_account on appointment (account_id);

create table support_request (
    id              uuid primary key,
    tenant_id       uuid                     not null,
    number          varchar(20)              not null,
    account_id      uuid                     not null,
    customer_name   varchar(201)             not null,
    customer_email  varchar(200)             not null,
    customer_phone  varchar(50),
    language        varchar(5)               not null,
    topic           varchar(20)              not null,
    reference_id    uuid,
    reference_label varchar(200),
    subject         varchar(200)             not null,
    status          varchar(20)              not null,
    opened_at       timestamp with time zone not null,
    last_message_at timestamp with time zone not null,
    closed_at       timestamp with time zone,
    created_at      timestamp with time zone not null,
    updated_at      timestamp with time zone,
    created_by      varchar(100),
    updated_by      varchar(100),
    version         bigint                   not null default 0,
    constraint uq_support_request_number unique (tenant_id, number)
);

create index ix_support_request_account on support_request (tenant_id, account_id);
create index ix_support_request_status on support_request (tenant_id, status, last_message_at);

create table support_message (
    request_id  uuid                     not null references support_request (id) on delete cascade,
    position    integer                  not null,
    from_staff  boolean                  not null,
    author_name varchar(201)             not null,
    body        varchar(4000)            not null,
    sent_at     timestamp with time zone not null,
    primary key (request_id, position)
);
