-- Fase 1: tutte le entita' estendono BaseEntity (audit + optimistic locking).
-- Colonne aggiunte: updated_at, created_by, updated_by, version (appointment ha gia' version).

-- tenant
alter table tenant add column updated_at timestamp with time zone;
alter table tenant add column created_by varchar(100);
alter table tenant add column updated_by varchar(100);
alter table tenant add column version bigint not null default 0;

-- location
alter table location add column updated_at timestamp with time zone;
alter table location add column created_by varchar(100);
alter table location add column updated_by varchar(100);
alter table location add column version bigint not null default 0;

-- user_account
alter table user_account add column updated_at timestamp with time zone;
alter table user_account add column created_by varchar(100);
alter table user_account add column updated_by varchar(100);
alter table user_account add column version bigint not null default 0;

-- membership
alter table membership add column updated_at timestamp with time zone;
alter table membership add column created_by varchar(100);
alter table membership add column updated_by varchar(100);
alter table membership add column version bigint not null default 0;

-- customer
alter table customer add column updated_at timestamp with time zone;
alter table customer add column created_by varchar(100);
alter table customer add column updated_by varchar(100);
alter table customer add column version bigint not null default 0;

-- notification
alter table notification add column created_at timestamp with time zone not null default current_timestamp;
alter table notification add column updated_at timestamp with time zone;
alter table notification add column created_by varchar(100);
alter table notification add column updated_by varchar(100);
alter table notification add column version bigint not null default 0;

-- staff_category
alter table staff_category add column updated_at timestamp with time zone;
alter table staff_category add column created_by varchar(100);
alter table staff_category add column updated_by varchar(100);
alter table staff_category add column version bigint not null default 0;

-- skill
alter table skill add column updated_at timestamp with time zone;
alter table skill add column created_by varchar(100);
alter table skill add column updated_by varchar(100);
alter table skill add column version bigint not null default 0;

-- service_offering
alter table service_offering add column updated_at timestamp with time zone;
alter table service_offering add column created_by varchar(100);
alter table service_offering add column updated_by varchar(100);
alter table service_offering add column version bigint not null default 0;

-- operator
alter table operator add column updated_at timestamp with time zone;
alter table operator add column created_by varchar(100);
alter table operator add column updated_by varchar(100);
alter table operator add column version bigint not null default 0;

-- work_shift
alter table work_shift add column updated_at timestamp with time zone;
alter table work_shift add column created_by varchar(100);
alter table work_shift add column updated_by varchar(100);
alter table work_shift add column version bigint not null default 0;

-- absence
alter table absence add column updated_at timestamp with time zone;
alter table absence add column created_by varchar(100);
alter table absence add column updated_by varchar(100);
alter table absence add column version bigint not null default 0;

-- booking_rules
alter table booking_rules add column updated_at timestamp with time zone;
alter table booking_rules add column created_by varchar(100);
alter table booking_rules add column updated_by varchar(100);
alter table booking_rules add column version bigint not null default 0;

-- recurring_series
alter table recurring_series add column updated_at timestamp with time zone;
alter table recurring_series add column created_by varchar(100);
alter table recurring_series add column updated_by varchar(100);
alter table recurring_series add column version bigint not null default 0;

-- appointment
alter table appointment add column updated_at timestamp with time zone;
alter table appointment add column created_by varchar(100);
alter table appointment add column updated_by varchar(100);

-- waiting_list_entry
alter table waiting_list_entry add column updated_at timestamp with time zone;
alter table waiting_list_entry add column created_by varchar(100);
alter table waiting_list_entry add column updated_by varchar(100);
alter table waiting_list_entry add column version bigint not null default 0;
