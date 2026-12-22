-- Cedolini: chiusura dei mesi, Libro unico, pubblicazione ai dipendenti e correzioni.

create table payroll_settings (
    id                  uuid primary key,
    tenant_id           uuid not null,
    official_from       date,
    company_name        varchar(200),
    company_tax_code    varchar(30),
    company_address     varchar(300),
    inps_number         varchar(50),
    inail_number        varchar(50),
    inail_authorization varchar(100),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint not null default 0,
    constraint uq_payroll_settings unique (tenant_id)
);

create table payroll_month (
    id           uuid primary key,
    tenant_id    uuid                     not null,
    month_on     date                     not null,
    official     boolean                  not null,
    closed_at    timestamp with time zone not null,
    closed_by    varchar(150),
    published_at timestamp with time zone,
    first_sheet  integer                  not null,
    sheets       integer                  not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint not null default 0,
    constraint uq_payroll_month unique (tenant_id, month_on)
);

create table payroll_closed_slip (
    id          uuid primary key,
    tenant_id   uuid        not null,
    month_on    date        not null,
    employee_id uuid        not null,
    kind        varchar(20) not null,
    position    integer     not null,
    content     text        not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint not null default 0,
    constraint uq_payroll_closed_slip unique (tenant_id, month_on, employee_id, kind)
);

create index ix_payroll_closed_slip_person on payroll_closed_slip (tenant_id, employee_id);

create table payroll_register (
    id        uuid primary key,
    tenant_id uuid  not null,
    month_on  date  not null,
    content   bytea not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint not null default 0,
    constraint uq_payroll_register unique (tenant_id, month_on)
);

alter table payroll_entry add column corrected_month date;

create index ix_payroll_entry_corrected on payroll_entry (tenant_id, corrected_month);
