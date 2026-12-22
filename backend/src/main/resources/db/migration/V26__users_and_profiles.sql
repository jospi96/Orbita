-- Gestione utenti: profili personalizzati dell'azienda (insiemi di permessi) e accesso sospendibile
-- per singola azienda. I profili predefiniti restano nel codice (SystemRole).

create table access_profile (
    id          uuid primary key,
    tenant_id   uuid                     not null,
    name        varchar(80)              not null,
    description varchar(300),
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint                   not null default 0,
    constraint uq_access_profile_name unique (tenant_id, name)
);

create table access_profile_permission (
    profile_id uuid        not null references access_profile (id),
    permission varchar(50) not null,
    primary key (profile_id, permission)
);

create table membership_profile (
    membership_id uuid not null references membership (id),
    profile_id    uuid not null references access_profile (id),
    primary key (membership_id, profile_id)
);
create index ix_membership_profile_profile on membership_profile (profile_id);

alter table membership add column active boolean not null default true;
