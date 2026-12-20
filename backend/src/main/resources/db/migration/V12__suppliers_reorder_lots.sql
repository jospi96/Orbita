-- E-commerce E3: fornitori, riordino, ordini ai fornitori, lotti, scadenze e numeri di serie.

alter table inventory_policy add column track_lots boolean not null default false;
alter table inventory_policy add column track_expiry boolean not null default false;
alter table inventory_policy add column track_serials boolean not null default false;

alter table inventory_settings add column reorder_period_days integer not null default 30;
alter table inventory_settings add column safety_days integer not null default 7;
alter table inventory_settings add column purchase_order_counter integer not null default 0;

create table inventory_supplier (
    id uuid primary key,
    tenant_id uuid not null,
    name varchar(150) not null,
    email varchar(200),
    phone varchar(50),
    vat_number varchar(30),
    notes varchar(1000),
    active boolean not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version bigint not null default 0,
    constraint uq_inventory_supplier_name unique (tenant_id, name)
);

create table inventory_supplier_item (
    id uuid primary key,
    tenant_id uuid not null,
    supplier_id uuid not null references inventory_supplier (id),
    variant_id uuid not null,
    supplier_code varchar(64),
    purchase_price numeric(12, 4),
    lead_time_days integer not null,
    preferred boolean not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version bigint not null default 0,
    constraint uq_inventory_supplier_item unique (tenant_id, supplier_id, variant_id)
);

create table inventory_purchase_order (
    id uuid primary key,
    tenant_id uuid not null,
    number varchar(30) not null,
    supplier_id uuid not null references inventory_supplier (id),
    warehouse_id uuid not null references inventory_warehouse (id),
    status varchar(20) not null,
    expected_on date,
    note varchar(1000),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version bigint not null default 0,
    constraint uq_inventory_purchase_order_number unique (tenant_id, number)
);

create table inventory_purchase_order_line (
    id uuid primary key,
    tenant_id uuid not null,
    order_id uuid not null references inventory_purchase_order (id) on delete cascade,
    variant_id uuid not null,
    supplier_code varchar(64),
    quantity integer not null,
    received_quantity integer not null,
    unit_cost numeric(12, 4),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version bigint not null default 0
);

create table inventory_lot (
    id uuid primary key,
    tenant_id uuid not null,
    warehouse_id uuid not null references inventory_warehouse (id),
    variant_id uuid not null,
    lot_code varchar(64) not null,
    expires_on date,
    quantity integer not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version bigint not null default 0,
    constraint uq_inventory_lot unique (tenant_id, warehouse_id, variant_id, lot_code)
);

create table inventory_serial (
    id uuid primary key,
    tenant_id uuid not null,
    variant_id uuid not null,
    warehouse_id uuid not null references inventory_warehouse (id),
    serial varchar(100) not null,
    status varchar(20) not null,
    reference varchar(100),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version bigint not null default 0,
    constraint uq_inventory_serial unique (tenant_id, variant_id, serial)
);
