-- Consulenza: aziende clienti, offerte e commesse.
-- employee_id e' un riferimento logico a Gestione personale, senza foreign key.

-- Il settore Consulenza ora accende anche questo modulo, pure per le aziende gia' create.
insert into sector_profile_module (sector_profile_id, module_code)
values ('00000000-0000-0000-0000-000000000104', 'CONSULTING');

insert into tenant_module (tenant_id, module_code)
select t.id, 'CONSULTING' from tenant t where t.sector = 'CONSULTING';

insert into tenant_module (tenant_id, module_code)
select t.id, 'PERSONNEL' from tenant t
where t.sector = 'CONSULTING'
  and not exists (select 1 from tenant_module m where m.tenant_id = t.id and m.module_code = 'PERSONNEL');

create table consulting_settings (
    id                 uuid primary key,
    tenant_id          uuid                     not null unique,
    offer_valid_days   integer                  not null,
    letterhead         varchar(1000),
    offer_terms        varchar(4000),
    notification_email varchar(254),
    offer_counter      bigint                   not null,
    project_counter    bigint                   not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);

create table consulting_client (
    id           uuid primary key,
    tenant_id    uuid                     not null,
    name         varchar(200)             not null,
    vat_id       varchar(30),
    tax_code     varchar(20),
    sdi_code     varchar(7),
    pec          varchar(200),
    line         varchar(300),
    postal_code  varchar(20),
    city         varchar(100),
    province     varchar(50),
    country      varchar(2)               not null,
    payment_days integer                  not null,
    end_of_month boolean                  not null,
    notes        varchar(2000),
    active       boolean                  not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0,
    constraint uq_consulting_client_vat unique (tenant_id, vat_id)
);

create table consulting_client_contact (
    client_id uuid         not null references consulting_client (id) on delete cascade,
    position  integer      not null,
    name      varchar(150) not null,
    job_title varchar(100),
    email     varchar(254),
    phone     varchar(30),
    primary key (client_id, position)
);

create table consulting_offer (
    id             uuid primary key,
    tenant_id      uuid                     not null,
    number         varchar(20)              not null,
    token          varchar(64)              not null unique,
    client_id      uuid                     not null references consulting_client (id),
    contact_name   varchar(150)             not null,
    contact_email  varchar(254)             not null,
    title          varchar(200)             not null,
    starts_on      date,
    ends_on        date,
    valid_until    date                     not null,
    payment_days   integer                  not null,
    end_of_month   boolean                  not null,
    message        varchar(2000),
    terms          varchar(4000),
    internal_note  varchar(2000),
    status         varchar(20)              not null,
    revision       integer                  not null,
    sent_at        timestamp with time zone,
    answered_at    timestamp with time zone,
    answered_by    varchar(150),
    decline_reason varchar(1000),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0,
    constraint uq_consulting_offer_number unique (tenant_id, number)
);

create index ix_consulting_offer_client on consulting_offer (client_id);

create table consulting_offer_line (
    offer_id      uuid           not null references consulting_offer (id) on delete cascade,
    position      integer        not null,
    employee_id   uuid,
    employee_name varchar(201),
    description   varchar(300)   not null,
    unit          varchar(10)    not null,
    rate          numeric(12, 2) not null,
    quantity      numeric(10, 2) not null,
    primary key (offer_id, position)
);

create table consulting_project (
    id             uuid primary key,
    tenant_id      uuid                     not null,
    number         varchar(20)              not null,
    client_id      uuid                     not null references consulting_client (id),
    offer_id       uuid unique references consulting_offer (id),
    manager_id     uuid,
    title          varchar(200)             not null,
    purchase_order varchar(100),
    starts_on      date,
    ends_on        date,
    notes          varchar(2000),
    status         varchar(20)              not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0,
    constraint uq_consulting_project_number unique (tenant_id, number)
);

create index ix_consulting_project_client on consulting_project (client_id);

-- Ogni riga ha un id suo: le ore consuntivate faranno riferimento a questa.
create table consulting_project_line (
    id          uuid primary key,
    tenant_id   uuid                     not null,
    project_id  uuid                     not null references consulting_project (id),
    position    integer                  not null,
    employee_id uuid,
    description varchar(300)             not null,
    unit        varchar(10)              not null,
    rate        numeric(12, 2)           not null,
    budget      numeric(10, 2)           not null,
    starts_on   date,
    ends_on     date,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);

create index ix_consulting_project_line_project on consulting_project_line (project_id);
create index ix_consulting_project_line_employee on consulting_project_line (employee_id);
