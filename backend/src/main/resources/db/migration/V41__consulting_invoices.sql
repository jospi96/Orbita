-- Fatture della consulenza: documenti senza un ordine del negozio, proposta dalle ore e conferma del cliente.

-- Una fattura di servizi non nasce da un ordine: al suo posto ha una causale.
alter table billing_document alter column order_id drop not null;
alter table billing_document alter column order_number drop not null;
alter table billing_document add column subject varchar(200);
alter table billing_document add column due_on date;
alter table billing_document add column iban varchar(34);
alter table billing_document_line alter column quantity type numeric(12, 2);
alter table billing_document_line add column unit varchar(10);
alter table billing_document_line add column purchase_order varchar(100);
alter table billing_settings add column iban varchar(34);

-- IVA delle prestazioni; sul cliente vuota = quella delle impostazioni.
alter table consulting_settings add column vat_rate numeric(5, 2) not null default 22;
alter table consulting_settings add column vat_nature varchar(4);
alter table consulting_settings add column vat_note varchar(100);
alter table consulting_client add column vat_rate numeric(5, 2);
alter table consulting_client add column vat_nature varchar(4);
alter table consulting_client add column vat_note varchar(100);

-- Il cliente deve confermare le ore prima della fattura.
alter table consulting_project add column confirm_hours boolean not null default false;

-- document_id e' un riferimento logico alla Fatturazione, senza foreign key.
create table consulting_invoice (
    id            uuid primary key,
    tenant_id     uuid                     not null,
    client_id     uuid                     not null references consulting_client (id),
    document_id   uuid                     not null,
    number        varchar(20)              not null,
    month_on      date                     not null,
    issued_on     date                     not null,
    due_on        date                     not null,
    taxable       numeric(12, 2)           not null,
    total         numeric(12, 2)           not null,
    credited_on   date,
    credit_id     uuid,
    credit_number varchar(20),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0
);

create index ix_consulting_invoice_client on consulting_invoice (client_id);

-- Cosa e' gia' stato fatturato: riga di commessa e mese (nullo se a corpo).
create table consulting_invoice_line (
    invoice_id      uuid           not null references consulting_invoice (id) on delete cascade,
    position        integer        not null,
    project_id      uuid           not null,
    project_line_id uuid           not null,
    month_on        date,
    quantity        numeric(12, 2) not null,
    rate            numeric(12, 2) not null,
    primary key (invoice_id, position)
);

create index ix_consulting_invoice_line_work on consulting_invoice_line (project_line_id);

-- Ore di una commessa in un mese mandate al cliente. Una nuova richiesta sostituisce la precedente.
create table consulting_confirmation (
    id            uuid primary key,
    tenant_id     uuid                     not null,
    project_id    uuid                     not null references consulting_project (id),
    month_on      date                     not null,
    token         varchar(64)              not null unique,
    contact_name  varchar(150)             not null,
    contact_email varchar(254)             not null,
    status        varchar(20)              not null,
    sent_at       timestamp with time zone not null,
    answered_at   timestamp with time zone,
    answered_by   varchar(150),
    note          varchar(1000),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0,
    constraint uq_consulting_confirmation_month unique (project_id, month_on)
);

create table consulting_confirmation_row (
    confirmation_id uuid          not null references consulting_confirmation (id) on delete cascade,
    position        integer       not null,
    day_on          date          not null,
    project_line_id uuid          not null,
    employee_name   varchar(201),
    description     varchar(300)  not null,
    hours           numeric(4, 2) not null,
    primary key (confirmation_id, position)
);
