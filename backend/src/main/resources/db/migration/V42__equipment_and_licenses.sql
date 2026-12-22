-- Richieste di hardware e licenze, dotazioni in uso alle persone e posti delle licenze.
-- variant_id, warehouse_id e hold_id sono del magazzino e del catalogo: nessuna foreign key tra moduli.

-- Senza riga il secondo via libera scatta sopra 500 euro. approval_limit nullo = mai.
create table workforce_equipment_settings (
    id                  uuid primary key,
    tenant_id           uuid                     not null unique,
    approval_limit      numeric(10, 2),
    renewal_notice_days integer                  not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);

-- Articoli che le persone possono chiedere, scelti dal catalogo.
create table workforce_equipment_item (
    settings_id uuid not null references workforce_equipment_settings (id) on delete cascade,
    variant_id  uuid not null,
    primary key (settings_id, variant_id)
);

create table workforce_license (
    id             uuid primary key,
    tenant_id      uuid                     not null,
    name           varchar(200)             not null,
    supplier       varchar(200),
    seats          integer                  not null,
    seat_cost      numeric(10, 2),
    renews_on      date,
    renewal_months integer                  not null,
    note           varchar(1000),
    active         boolean                  not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);
create index ix_workforce_license_tenant on workforce_license (tenant_id, name);

create table workforce_equipment_request (
    id             uuid primary key,
    tenant_id      uuid                     not null,
    employee_id    uuid                     not null references workforce_employee (id),
    kind           varchar(20)              not null,
    variant_id     uuid,
    license_id     uuid references workforce_license (id),
    name           varchar(300)             not null,
    motive         varchar(1000)            not null,
    urgency        varchar(20)              not null,
    estimated_cost numeric(10, 2),
    status         varchar(20)              not null,
    approved_by    varchar(150),
    decided_by     varchar(150),
    decided_at     timestamp with time zone,
    reason         varchar(500),
    hold_id        uuid,
    supply_note    varchar(200),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);
create index ix_workforce_equipment_request_employee on workforce_equipment_request (employee_id, created_at);
create index ix_workforce_equipment_request_status on workforce_equipment_request (tenant_id, status);
create index ix_workforce_equipment_request_variant on workforce_equipment_request (tenant_id, variant_id, status);

create table workforce_equipment (
    id           uuid primary key,
    tenant_id    uuid                     not null,
    employee_id  uuid                     not null references workforce_employee (id),
    request_id   uuid references workforce_equipment_request (id),
    kind         varchar(20)              not null,
    variant_id   uuid,
    license_id   uuid references workforce_license (id),
    name         varchar(300)             not null,
    serial       varchar(100),
    warehouse_id uuid,
    reference    varchar(100)             not null,
    note         varchar(500),
    assigned_on  date                     not null,
    assigned_by  varchar(150)             not null,
    confirmed_on date,
    returned_on  date,
    returned_to  varchar(150),
    outcome      varchar(20),
    return_note  varchar(500),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);
create index ix_workforce_equipment_employee on workforce_equipment (employee_id, returned_on);
create index ix_workforce_equipment_tenant on workforce_equipment (tenant_id, returned_on);
create index ix_workforce_equipment_license on workforce_equipment (license_id, returned_on);
