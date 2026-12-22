-- Domande dalla home: si scrive anche senza account e si segue la conversazione con un link segreto.
alter table support_request alter column account_id drop not null;
alter table support_request add column link_token varchar(50);
alter table support_request add constraint uq_support_request_link_token unique (link_token);

create table support_settings (
    id          uuid primary key,
    tenant_id   uuid                     not null,
    -- Dove arrivano le domande dei clienti; nullo = agli amministratori dell'azienda.
    staff_email varchar(200),
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint                   not null default 0,
    constraint uq_support_settings_tenant unique (tenant_id)
);
