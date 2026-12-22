-- Gestione personale: persone, contratti nazionali con i minimi per data, contratti e costo del lavoro.
-- Nessuna foreign key verso tabelle di altri moduli: tenant_id e user_id sono riferimenti logici.

insert into sector_profile (id, sector, display_name, description, default_ui_template, created_at, created_by)
values ('00000000-0000-0000-0000-000000000104', 'CONSULTING', 'Consulenza',
        'Società che vendono il lavoro dei propri consulenti, con personale, contratti e costo orario.',
        'PROFESSIONALE', current_timestamp, 'system');

insert into sector_profile_module (sector_profile_id, module_code)
values ('00000000-0000-0000-0000-000000000104', 'PERSONNEL');

create table workforce_employee (
    id         uuid primary key,
    tenant_id  uuid                     not null,
    kind       varchar(20)              not null,
    first_name varchar(100)             not null,
    last_name  varchar(100)             not null,
    email      varchar(254),
    phone      varchar(30),
    tax_code   varchar(16),
    vat_number varchar(30),
    job_title  varchar(150),
    skills     varchar(1000),
    manager_id uuid references workforce_employee (id),
    user_id    uuid,
    notes      varchar(2000),
    active     boolean                  not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0,
    constraint uq_workforce_employee_tax_code unique (tenant_id, tax_code),
    constraint uq_workforce_employee_user unique (tenant_id, user_id)
);

create table workforce_agreement (
    id              uuid primary key,
    tenant_id       uuid                     not null,
    name            varchar(150)             not null,
    months_per_year integer                  not null,
    hourly_divisor  numeric(6, 2)            not null,
    weekly_hours    numeric(5, 2)            not null,
    leave_hours     numeric(6, 2)            not null,
    permit_hours    numeric(6, 2)            not null,
    expires_on      date,
    notes           varchar(1000),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0,
    constraint uq_workforce_agreement_name unique (tenant_id, name)
);

create table workforce_agreement_minimum (
    agreement_id uuid           not null references workforce_agreement (id) on delete cascade,
    position     integer        not null,
    level_code   varchar(20)    not null,
    valid_from   date           not null,
    amount       numeric(10, 2) not null,
    primary key (agreement_id, position)
);

-- Un cambio di stipendio e' una riga nuova. Importi mensili lordi a tempo pieno.
create table workforce_contract (
    id                uuid primary key,
    tenant_id         uuid                     not null,
    employee_id       uuid                     not null references workforce_employee (id),
    starts_on         date                     not null,
    ends_on           date,
    agreement_id      uuid references workforce_agreement (id),
    level_code        varchar(20),
    part_time_percent numeric(5, 2)            not null,
    base_pay          numeric(10, 2)           not null,
    seniority_pay     numeric(10, 2)           not null,
    superminimum      numeric(10, 2)           not null,
    daily_rate        numeric(10, 2),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0,
    constraint uq_workforce_contract_start unique (employee_id, starts_on)
);

create index ix_workforce_contract_agreement on workforce_contract (agreement_id);

create table workforce_cost_settings (
    id                   uuid primary key,
    tenant_id            uuid                     not null unique,
    contribution_percent numeric(5, 2)            not null,
    severance_divisor    numeric(5, 2)            not null,
    holiday_hours        numeric(6, 2)            not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);
