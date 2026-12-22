-- Ordini dei marketplace: ordini come gli altri, con la loro origine e i dati che mancano.

alter table shop_order add column marketplace_code varchar(60);
alter table shop_order add column marketplace_name varchar(100);
alter table shop_order add column marketplace_order_id varchar(100);
-- falso se la merce parte dai magazzini del marketplace
alter table shop_order add column marketplace_own_stock boolean;
alter table shop_order add column marketplace_paid_at timestamp with time zone;
alter table shop_order add column marketplace_refunded numeric(12, 2);
alter table shop_order add column marketplace_shipped_at timestamp with time zone;
alter table shop_order add column marketplace_carrier varchar(100);
alter table shop_order add column marketplace_tracking varchar(100);

-- lo stesso ordine letto due volte non deve diventare due ordini
alter table shop_order add constraint ux_shop_order_marketplace
    unique (tenant_id, marketplace_code, marketplace_order_id);

-- Cosa manca a un ordine: lo aggiunge l'operatore.
create table shop_order_gap (
    order_id uuid        not null references shop_order (id) on delete cascade,
    gap      varchar(20) not null,
    primary key (order_id, gap)
);
