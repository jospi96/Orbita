-- Ore dei consulenti, assenze con saldo e calendario di lavoro.
-- Nessuna foreign key tra moduli: employee_id in "consulting" e' un riferimento logico.

-- Senza riga valgono lunedi'-venerdi' e nessuna festa oltre a quelle nazionali.
create table workforce_calendar (
    id        uuid primary key,
    tenant_id uuid                     not null unique,
    work_days varchar(80)              not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);

create table workforce_calendar_closure (
    calendar_id uuid         not null references workforce_calendar (id) on delete cascade,
    position    integer      not null,
    day_on      date         not null,
    name        varchar(100) not null,
    primary key (calendar_id, position)
);

-- Punto di partenza del saldo; le ore annue nulle si prendono dal contratto nazionale.
create table workforce_leave_account (
    id               uuid primary key,
    tenant_id        uuid                     not null,
    employee_id      uuid                     not null unique references workforce_employee (id),
    counted_from     date                     not null,
    vacation_opening numeric(7, 2)            not null,
    permit_opening   numeric(7, 2)            not null,
    vacation_year    numeric(6, 2),
    permit_year      numeric(6, 2),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);

-- Della malattia si tiene solo il protocollo del certificato, mai la diagnosi.
create table workforce_absence (
    id          uuid primary key,
    tenant_id   uuid                     not null,
    employee_id uuid                     not null references workforce_employee (id),
    type        varchar(20)              not null,
    starts_on   date                     not null,
    ends_on     date                     not null,
    hours       numeric(4, 2),
    certificate varchar(50),
    note        varchar(500),
    status      varchar(20)              not null,
    decided_by  varchar(150),
    decided_at  timestamp with time zone,
    reason      varchar(500),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);

create index ix_workforce_absence_employee on workforce_absence (employee_id, starts_on);

-- Attivita' che non si fatturano: formazione, riunioni interne, attesa tra due commesse.
create table consulting_activity (
    id        uuid primary key,
    tenant_id uuid                     not null,
    name      varchar(100)             not null,
    active    boolean                  not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0,
    constraint uq_consulting_activity_name unique (tenant_id, name)
);

create table consulting_timesheet (
    id           uuid primary key,
    tenant_id    uuid                     not null,
    employee_id  uuid                     not null,
    month_on     date                     not null,
    status       varchar(20)              not null,
    submitted_at timestamp with time zone,
    decided_by   varchar(150),
    decided_at   timestamp with time zone,
    reason       varchar(500),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0,
    constraint uq_consulting_timesheet_month unique (employee_id, month_on)
);

create table consulting_time_entry (
    id              uuid primary key,
    tenant_id       uuid                     not null,
    timesheet_id    uuid                     not null references consulting_timesheet (id),
    day_on          date                     not null,
    project_line_id uuid references consulting_project_line (id),
    activity_id     uuid references consulting_activity (id),
    hours           numeric(4, 2)            not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0,
    constraint ck_consulting_time_entry_work check (
        (project_line_id is null and activity_id is not null)
        or (project_line_id is not null and activity_id is null))
);

create index ix_consulting_time_entry_timesheet on consulting_time_entry (timesheet_id);
create index ix_consulting_time_entry_line on consulting_time_entry (project_line_id);

alter table consulting_settings add column hours_per_day numeric(4, 2) not null default 8;
alter table consulting_settings add column budget_alert_percent integer not null default 80;

-- Chi segue l'offerta: diventa il responsabile della commessa.
alter table consulting_offer add column manager_id uuid;
