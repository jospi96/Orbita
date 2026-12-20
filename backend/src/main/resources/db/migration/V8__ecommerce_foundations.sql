-- E-commerce E0: settore del commercio e stato delle estensioni per azienda.
-- Nessuna foreign key verso tabelle di altri moduli: tenant_id e' un riferimento logico.

insert into sector_profile (id, sector, display_name, description, default_ui_template, created_at, created_by)
values ('00000000-0000-0000-0000-000000000103', 'RETAIL', 'Commercio',
        'Aziende che vendono prodotti fisici o virtuali, anche con un negozio online.',
        'CLASSICO', current_timestamp, 'system');

insert into sector_profile_module (sector_profile_id, module_code)
values ('00000000-0000-0000-0000-000000000103', 'ECOMMERCE');

create table tenant_extension (
    id         uuid primary key,
    tenant_id  uuid                     not null,
    code       varchar(100)             not null,
    enabled    boolean                  not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version    bigint                   not null default 0,
    constraint uq_tenant_extension_code unique (tenant_id, code)
);

create table tenant_extension_setting (
    tenant_extension_id uuid          not null references tenant_extension (id) on delete cascade,
    setting_key         varchar(100)  not null,
    setting_value       varchar(2000) not null,
    primary key (tenant_extension_id, setting_key)
);
