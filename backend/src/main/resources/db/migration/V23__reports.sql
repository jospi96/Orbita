-- E-commerce E9: report periodici via email. I dati dei report si calcolano da ordini e magazzino.

create table report_schedule (
    id          uuid primary key,
    tenant_id   uuid                     not null,
    report_type varchar(30)              not null,
    file_format varchar(10)              not null,
    frequency   varchar(10)              not null,
    recipients  varchar(1000)            not null,
    enabled     boolean                  not null,
    next_run_on date                     not null,
    last_run_at timestamp with time zone,
    last_error  varchar(500),
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone,
    created_by  varchar(100),
    updated_by  varchar(100),
    version     bigint                   not null default 0
);
create index ix_report_schedule_tenant on report_schedule (tenant_id);
create index ix_report_schedule_due on report_schedule (enabled, next_run_on);

-- File allegato a un messaggio diretto; si cancella dopo l'invio.
alter table notification add column attachment_name varchar(150);
alter table notification add column attachment_type varchar(100);
alter table notification add column attachment bytea;

-- I report leggono gli ordini incassati in un periodo e le vendite di magazzino di quegli ordini.
create index ix_shop_order_paid on shop_order (tenant_id, paid_at);
create index ix_inventory_movement_reference on inventory_movement (tenant_id, reference);

