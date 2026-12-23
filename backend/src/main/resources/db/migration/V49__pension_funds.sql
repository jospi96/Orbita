-- Fondi pensione: fondi dell'azienda, scelta di ogni persona e comunicazioni gia' inviate.

create table payroll_pension_fund (
    id                uuid primary key,
    tenant_id         uuid          not null,
    name              varchar(150)  not null,
    register_number   varchar(20),
    iban              varchar(34),
    base              varchar(20)   not null,
    employee_percent  numeric(6, 3) not null,
    company_percent   numeric(6, 3) not null,
    severance_percent numeric(6, 3) not null,
    period            varchar(20)   not null,
    due_day           integer       not null,
    reference_pattern varchar(140),
    notes             varchar(1000),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint not null default 0,
    constraint uq_payroll_pension_fund unique (tenant_id, name)
);

alter table payroll_profile add column pension_fund_id uuid references payroll_pension_fund (id);
alter table payroll_profile add column pension_from date;
alter table payroll_profile add column pension_until date;
alter table payroll_profile add column pension_automatic boolean not null default false;
alter table payroll_profile add column pension_employee_percent numeric(6, 3);
alter table payroll_profile add column pension_company_percent numeric(6, 3);
alter table payroll_profile add column pension_severance_percent numeric(6, 3);

-- Contributi al fondo versati nell'anno prima del primo cedolino di Orbita, senza il TFR.
alter table payroll_opening add column pension numeric(10, 2) not null default 0;

create table payroll_pension_report (
    id        uuid primary key,
    tenant_id uuid           not null,
    fund_id   uuid           not null references payroll_pension_fund (id),
    from_on   date           not null,
    sent_on   date           not null,
    sent_by   varchar(150),
    total     numeric(12, 2) not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint not null default 0,
    constraint uq_payroll_pension_report unique (tenant_id, fund_id, from_on)
);
