-- Fasi 4-6: profili di settore, tema e immagini, parametri della piattaforma, registro attività.
-- Nessuna foreign key verso tabelle di altri moduli: tenant_id e gli id delle immagini sono riferimenti logici.

create table sector_profile (
    id                  uuid primary key,
    sector              varchar(50)              not null unique,
    display_name        varchar(100)             not null,
    description         varchar(500),
    default_ui_template varchar(50)              not null,
    created_at          timestamp with time zone not null,
    updated_at          timestamp with time zone,
    created_by          varchar(100),
    updated_by          varchar(100),
    version             bigint                   not null default 0
);

create table sector_profile_module (
    sector_profile_id uuid        not null references sector_profile (id),
    module_code       varchar(50) not null,
    primary key (sector_profile_id, module_code)
);

insert into sector_profile (id, sector, display_name, description, default_ui_template, created_at, created_by)
values ('00000000-0000-0000-0000-000000000101', 'HAIRDRESSER', 'Parrucchiere',
        'Categorie donna e uomo, servizi di taglio, piega, colore e barba con le relative competenze.',
        'CLASSICO', current_timestamp, 'system'),
       ('00000000-0000-0000-0000-000000000102', 'MECHANIC', 'Officina',
        'Meccanici ed elettrauto, servizi di tagliando, cambio gomme e diagnosi.',
        'CLASSICO', current_timestamp, 'system');

insert into sector_profile_module (sector_profile_id, module_code)
values ('00000000-0000-0000-0000-000000000101', 'AGENDA'),
       ('00000000-0000-0000-0000-000000000102', 'AGENDA');

create table theme_settings (
    id               uuid primary key,
    tenant_id        uuid unique,
    template         varchar(50)              not null,
    primary_color    varchar(7)               not null,
    secondary_color  varchar(7)               not null,
    background_color varchar(7)               not null,
    surface_color    varchar(7)               not null,
    text_color       varchar(7)               not null,
    font_family      varchar(100)             not null,
    radius_px        integer                  not null,
    logo_id          uuid,
    favicon_id       uuid,
    cover_id         uuid,
    created_at       timestamp with time zone not null,
    updated_at       timestamp with time zone,
    created_by       varchar(100),
    updated_by       varchar(100),
    version          bigint                   not null default 0
);

-- Tema della piattaforma (tenant_id nullo): vale per i saloni senza un tema proprio.
insert into theme_settings (id, tenant_id, template, primary_color, secondary_color, background_color,
                            surface_color, text_color, font_family, radius_px, created_at, created_by)
values ('00000000-0000-0000-0000-000000000201', null, 'CLASSICO', '#4F46E5', '#0EA5E9', '#F5F6FA',
        '#FFFFFF', '#1F2937', 'Inter', 12, current_timestamp, 'system');

create table media_asset (
    id                uuid primary key,
    tenant_id         uuid,
    kind              varchar(20)              not null,
    content_type      varchar(100)             not null,
    size_bytes        bigint                   not null,
    storage_key       varchar(200)             not null unique,
    original_filename varchar(255),
    created_at        timestamp with time zone not null,
    updated_at        timestamp with time zone,
    created_by        varchar(100),
    updated_by        varchar(100),
    version           bigint                   not null default 0
);

create table platform_settings (
    id                            uuid primary key,
    email_enabled                 boolean                  not null,
    telegram_enabled              boolean                  not null,
    whatsapp_enabled              boolean                  not null,
    rejection_window_minutes      integer                  not null,
    min_booking_notice_minutes    integer                  not null,
    min_cancellation_notice_hours integer                  not null,
    reconfirmation_days_before    integer                  not null,
    created_at                    timestamp with time zone not null,
    updated_at                    timestamp with time zone,
    created_by                    varchar(100),
    updated_by                    varchar(100),
    version                       bigint                   not null default 0
);

insert into platform_settings (id, email_enabled, telegram_enabled, whatsapp_enabled, rejection_window_minutes,
                               min_booking_notice_minutes, min_cancellation_notice_hours,
                               reconfirmation_days_before, created_at, created_by)
values ('00000000-0000-0000-0000-000000000301', true, true, false, 120, 180, 24, 2, current_timestamp, 'system');

create table activity_entry (
    id          uuid primary key,
    occurred_at timestamp with time zone not null,
    actor_id    uuid,
    actor_name  varchar(200)             not null,
    tenant_id   uuid,
    action      varchar(50)              not null,
    summary     varchar(500)             not null,
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint                   not null default 0
);

create index ix_activity_entry_occurred on activity_entry (occurred_at desc);
