-- Cedolini: quanto ricevuto nell'anno prima di Orbita, per il conguaglio di fine anno o di fine rapporto.

create table payroll_opening (
    id                 uuid primary key,
    tenant_id          uuid           not null,
    employee_id        uuid           not null,
    pay_year           integer        not null,
    from_month         integer        not null,
    contribution_base  numeric(12, 2) not null,
    extra_contribution numeric(10, 2) not null,
    taxable            numeric(12, 2) not null,
    tax_paid           numeric(12, 2) not null,
    exempt_sum         numeric(10, 2) not null,
    bonus              numeric(10, 2) not null,
    work_days          integer        not null,
    severance          numeric(12, 2) not null,
    severance_fund     numeric(12, 2) not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint not null default 0,
    constraint uq_payroll_opening unique (tenant_id, employee_id, pay_year)
);

alter table payroll_profile add column fixed_term boolean not null default false;
