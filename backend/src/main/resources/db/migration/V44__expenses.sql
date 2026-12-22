-- Trasferte e note spese. target_id e' il lavoro di un altro modulo (una commessa): nessuna foreign key.

create table workforce_expense_settings (
    id                uuid primary key,
    tenant_id         uuid                     not null unique,
    mileage_rate      numeric(6, 4),
    allowance_italy   numeric(10, 2)           not null,
    allowance_abroad  numeric(10, 2)           not null,
    exempt_italy      numeric(10, 2)           not null,
    exempt_abroad     numeric(10, 2)           not null,
    receipts_required boolean                  not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);

create table workforce_expense_report (
    id             uuid primary key,
    tenant_id      uuid                     not null,
    employee_id    uuid                     not null references workforce_employee (id),
    title          varchar(200)             not null,
    area           varchar(20)              not null,
    destination    varchar(200),
    starts_on      date                     not null,
    ends_on        date                     not null,
    target_id      uuid,
    target_label   varchar(300),
    allowance_days numeric(5, 1)            not null,
    allowance      numeric(10, 2)           not null,
    taxable        numeric(10, 2)           not null,
    status         varchar(20)              not null,
    submitted_at   timestamp with time zone,
    decided_by     varchar(150),
    reason         varchar(500),
    reimbursed_on  date,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);
create index ix_workforce_expense_report_employee on workforce_expense_report (employee_id, starts_on);
create index ix_workforce_expense_report_status on workforce_expense_report (tenant_id, status);
create index ix_workforce_expense_report_target on workforce_expense_report (target_id);

create table workforce_expense_item (
    id          uuid primary key,
    tenant_id   uuid                     not null,
    report_id   uuid                     not null references workforce_expense_report (id) on delete cascade,
    position    integer                  not null,
    day_on      date                     not null,
    kind        varchar(20)              not null,
    description varchar(300)             not null,
    amount      numeric(10, 2)           not null,
    km          numeric(8, 1),
    traceable   boolean                  not null,
    rebillable  boolean                  not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);
create index ix_workforce_expense_item_report on workforce_expense_item (report_id);

create table workforce_expense_receipt (
    id         uuid primary key,
    tenant_id  uuid                     not null,
    item_id    uuid                     not null unique references workforce_expense_item (id) on delete cascade,
    file_name  varchar(150)             not null,
    media_type varchar(100)             not null,
    content    bytea                    not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);

-- Note spese riaddebitate in una fattura della consulenza.
create table consulting_invoice_expense (
    invoice_id uuid           not null references consulting_invoice (id) on delete cascade,
    position   integer        not null,
    report_id  uuid           not null,
    project_id uuid           not null references consulting_project (id),
    amount     numeric(12, 2) not null,
    primary key (invoice_id, position)
);
create index ix_consulting_invoice_expense_report on consulting_invoice_expense (report_id);
