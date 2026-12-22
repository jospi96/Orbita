-- Cedolini: regole con le date, voci di paga e dati fiscali. Nessuna foreign key verso la Gestione personale:
-- employee_id e agreement_id sono riferimenti logici.

create table payroll_tax_rules (
    id         uuid primary key,
    tenant_id  uuid not null,
    valid_from date not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint not null default 0,
    constraint uq_payroll_tax_rules unique (tenant_id, valid_from)
);
create table payroll_tax_amount (
    rules_id uuid           not null references payroll_tax_rules (id) on delete cascade,
    code     varchar(40)    not null,
    amount   numeric(12, 4) not null,
    primary key (rules_id, code)
);
create table payroll_tax_bracket (
    rules_id uuid          not null references payroll_tax_rules (id) on delete cascade,
    position integer       not null,
    up_to    numeric(12, 2),
    percent  numeric(6, 3) not null,
    primary key (rules_id, position)
);
create table payroll_exempt_bracket (
    rules_id uuid          not null references payroll_tax_rules (id) on delete cascade,
    position integer       not null,
    up_to    numeric(12, 2),
    percent  numeric(6, 3) not null,
    primary key (rules_id, position)
);

create table payroll_agreement_rules (
    id           uuid primary key,
    tenant_id    uuid not null,
    agreement_id uuid not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint not null default 0,
    constraint uq_payroll_agreement_rules unique (tenant_id, agreement_id)
);
create table payroll_agreement_amount (
    rules_id uuid           not null references payroll_agreement_rules (id) on delete cascade,
    code     varchar(40)    not null,
    amount   numeric(12, 4) not null,
    primary key (rules_id, code)
);

create table payroll_item (
    id             uuid primary key,
    tenant_id      uuid          not null,
    name           varchar(100)  not null,
    kind           varchar(20)   not null,
    unit           varchar(20)   not null,
    hourly_percent numeric(6, 2) not null,
    contributed    boolean       not null,
    taxed          boolean       not null,
    severance      boolean       not null,
    active         boolean       not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint not null default 0,
    constraint uq_payroll_item unique (tenant_id, name)
);

create table payroll_entry (
    id          uuid primary key,
    tenant_id   uuid not null,
    employee_id uuid not null,
    month_on    date not null,
    item_id     uuid not null references payroll_item (id),
    note        varchar(200),
    quantity    numeric(8, 2),
    amount      numeric(10, 2),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint not null default 0,
    constraint ck_payroll_entry_value check (quantity is not null or amount is not null)
);
create index ix_payroll_entry_month on payroll_entry (tenant_id, month_on);
create index ix_payroll_entry_item on payroll_entry (item_id);

create table payroll_local_tax (
    id            uuid primary key,
    tenant_id     uuid           not null,
    kind          varchar(20)    not null,
    name          varchar(100)   not null,
    income_year   integer        not null,
    exempt_income numeric(12, 2) not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint not null default 0,
    constraint uq_payroll_local_tax unique (tenant_id, kind, name, income_year)
);
create table payroll_local_bracket (
    tax_id   uuid          not null references payroll_local_tax (id) on delete cascade,
    position integer       not null,
    up_to    numeric(12, 2),
    percent  numeric(6, 3) not null,
    primary key (tax_id, position)
);

create table payroll_profile (
    id               uuid primary key,
    tenant_id        uuid           not null,
    employee_id      uuid           not null,
    region           varchar(100),
    town             varchar(100),
    other_income     numeric(12, 2) not null,
    other_deductions numeric(10, 2) not null,
    bonuses          boolean        not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint not null default 0,
    constraint uq_payroll_profile unique (tenant_id, employee_id)
);

create table payroll_local_dues (
    id           uuid primary key,
    tenant_id    uuid           not null,
    employee_id  uuid           not null,
    pay_year     integer        not null,
    region_due   numeric(10, 2) not null,
    town_due     numeric(10, 2) not null,
    town_advance numeric(10, 2) not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint not null default 0,
    constraint uq_payroll_local_dues unique (tenant_id, employee_id, pay_year)
);
