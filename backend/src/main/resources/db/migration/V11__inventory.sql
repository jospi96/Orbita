-- E-commerce E2: magazzino. Le varianti sono del catalogo e si riferiscono solo per id.

create table inventory_warehouse (
    id uuid primary key,
    tenant_id uuid not null,
    name varchar(100) not null,
    address varchar(300),
    sell_online boolean not null,
    priority integer not null,
    active boolean not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version bigint not null default 0,
    constraint uq_inventory_warehouse_name unique (tenant_id, name)
);

create table inventory_stock (
    id uuid primary key,
    tenant_id uuid not null,
    warehouse_id uuid not null references inventory_warehouse (id),
    variant_id uuid not null,
    on_hand integer not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version bigint not null default 0,
    constraint uq_inventory_stock unique (tenant_id, warehouse_id, variant_id)
);

create index ix_inventory_stock_variant on inventory_stock (tenant_id, variant_id);

create table inventory_movement (
    id uuid primary key,
    tenant_id uuid not null,
    warehouse_id uuid not null references inventory_warehouse (id),
    variant_id uuid not null,
    type varchar(20) not null,
    quantity integer not null,
    unit_cost numeric(12, 4),
    reference varchar(100),
    note varchar(500),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version bigint not null default 0
);

create index ix_inventory_movement_variant on inventory_movement (tenant_id, variant_id, created_at);

create table inventory_item (
    id uuid primary key,
    tenant_id uuid not null,
    variant_id uuid not null,
    reorder_threshold integer,
    average_cost numeric(12, 4),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version bigint not null default 0,
    constraint uq_inventory_item unique (tenant_id, variant_id)
);

create table inventory_policy (
    id uuid primary key,
    tenant_id uuid not null,
    product_id uuid not null,
    track_stock boolean not null,
    allow_backorder boolean not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version bigint not null default 0,
    constraint uq_inventory_policy unique (tenant_id, product_id)
);

create table inventory_reservation (
    id uuid primary key,
    tenant_id uuid not null,
    reference varchar(100) not null,
    status varchar(20) not null,
    expires_at timestamp with time zone not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version bigint not null default 0
);

create index ix_inventory_reservation_status on inventory_reservation (tenant_id, status, expires_at);

create table inventory_reservation_line (
    reservation_id uuid    not null references inventory_reservation (id) on delete cascade,
    position       integer not null,
    variant_id     uuid    not null,
    warehouse_id   uuid references inventory_warehouse (id),
    quantity       integer not null,
    primary key (reservation_id, position)
);

create table inventory_settings (
    id uuid primary key,
    tenant_id uuid not null,
    reservation_minutes integer not null,
    charge_split_shipments boolean not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone,
    created_by varchar(100),
    updated_by varchar(100),
    version bigint not null default 0,
    constraint uq_inventory_settings unique (tenant_id)
);
