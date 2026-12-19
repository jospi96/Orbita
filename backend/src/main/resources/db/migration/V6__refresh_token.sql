-- Refresh token dello staff. Si salva solo l'hash SHA-256: il token in chiaro lo vede solo il client.
create table refresh_token (
    id          uuid primary key,
    user_id     uuid                     not null references user_account (id),
    tenant_id   uuid,
    token_hash  varchar(64)              not null unique,
    expires_at  timestamp with time zone not null,
    revoked_at  timestamp with time zone,
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint                   not null default 0
);

create index ix_refresh_token_user on refresh_token (user_id);
