-- Formato del file d'ordine per fornitore: separatore, decimali, intestazione e colonne scelte.
alter table inventory_supplier add column order_separator varchar(1) default ';' not null;
alter table inventory_supplier add column order_decimal_comma boolean default true not null;
alter table inventory_supplier add column order_header boolean default true not null;

create table inventory_supplier_order_column (
    supplier_id uuid        not null references inventory_supplier (id) on delete cascade,
    position    integer     not null,
    field       varchar(30) not null,
    header      varchar(60) not null,
    primary key (supplier_id, position)
);
