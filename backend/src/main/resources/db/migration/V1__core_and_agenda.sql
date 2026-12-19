-- =====================================================================
-- CORE
-- =====================================================================
create table tenant (
    id          uuid primary key,
    name        varchar(200) not null,
    sector      varchar(50)  not null,
    active      boolean      not null,
    created_at  timestamp with time zone not null
);

create table tenant_module (
    tenant_id   uuid        not null references tenant (id),
    module_code varchar(50) not null,
    primary key (tenant_id, module_code)
);

create table location (
    id          uuid primary key,
    tenant_id   uuid         not null references tenant (id),
    created_at  timestamp with time zone not null,
    name        varchar(200) not null,
    address     varchar(300),
    time_zone   varchar(50)  not null
);

create table opening_hours (
    location_id uuid        not null references location (id),
    day_of_week varchar(10) not null,
    opens_at    time        not null,
    closes_at   time        not null
);

create table user_account (
    id            uuid primary key,
    email         varchar(254) not null unique,
    phone         varchar(30),
    display_name  varchar(200) not null,
    password_hash varchar(200),
    active        boolean      not null,
    super_admin   boolean      not null,
    created_at    timestamp with time zone not null
);

create table membership (
    id          uuid primary key,
    tenant_id   uuid not null references tenant (id),
    created_at  timestamp with time zone not null,
    user_id     uuid not null references user_account (id),
    unique (tenant_id, user_id)
);

create table membership_role (
    membership_id uuid        not null references membership (id),
    role          varchar(50) not null,
    primary key (membership_id, role)
);

create table customer (
    id                     uuid primary key,
    tenant_id              uuid         not null references tenant (id),
    created_at             timestamp with time zone not null,
    first_name             varchar(100) not null,
    last_name              varchar(100) not null,
    phone                  varchar(30)  not null,
    email                  varchar(254),
    registered             boolean      not null,
    privacy_consent_at     timestamp with time zone not null,
    marketing_consent      boolean      not null,
    preferred_channel      varchar(20)  not null,
    telegram_chat_id       varchar(50),
    no_show_count          integer      not null,
    online_booking_blocked boolean      not null,
    notes                  varchar(2000)
);
create index ix_customer_phone on customer (tenant_id, phone);

create table notification (
    id             uuid primary key,
    tenant_id      uuid        not null references tenant (id),
    customer_id    uuid        not null references customer (id),
    appointment_id uuid,
    channel        varchar(20) not null,
    template       varchar(50) not null,
    scheduled_at   timestamp with time zone not null,
    sent_at        timestamp with time zone,
    status         varchar(20) not null,
    error          varchar(1000)
);
create index ix_notification_due on notification (status, scheduled_at);
create index ix_notification_appointment on notification (appointment_id);

-- =====================================================================
-- AGENDA - catalogo
-- =====================================================================
create table staff_category (
    id          uuid primary key,
    tenant_id   uuid         not null references tenant (id),
    created_at  timestamp with time zone not null,
    name        varchar(100) not null,
    sort_order  integer      not null,
    active      boolean      not null
);

create table skill (
    id          uuid primary key,
    tenant_id   uuid         not null references tenant (id),
    created_at  timestamp with time zone not null,
    name        varchar(100) not null,
    category_id uuid references staff_category (id),
    active      boolean      not null
);

create table service_offering (
    id              uuid primary key,
    tenant_id       uuid           not null references tenant (id),
    created_at      timestamp with time zone not null,
    name            varchar(150)   not null,
    category_id     uuid references staff_category (id),
    price           numeric(10, 2) not null,
    bookable_online boolean        not null,
    sort_order      integer        not null,
    active          boolean        not null
);

create table service_phase (
    service_id        uuid         not null references service_offering (id),
    position          integer      not null,
    name              varchar(100) not null,
    duration_minutes  integer      not null,
    occupies_operator boolean      not null,
    primary key (service_id, position)
);

create table service_required_skill (
    service_id uuid not null references service_offering (id),
    skill_id   uuid not null references skill (id),
    primary key (service_id, skill_id)
);

-- =====================================================================
-- AGENDA - staff
-- =====================================================================
create table operator (
    id              uuid primary key,
    tenant_id       uuid         not null references tenant (id),
    created_at      timestamp with time zone not null,
    display_name    varchar(100) not null,
    user_id         uuid references user_account (id),
    priority        integer      not null,
    bookable_online boolean      not null,
    color           varchar(7),
    active          boolean      not null
);

create table operator_location (
    operator_id uuid not null references operator (id),
    location_id uuid not null references location (id),
    primary key (operator_id, location_id)
);

create table operator_category (
    operator_id uuid not null references operator (id),
    category_id uuid not null references staff_category (id),
    primary key (operator_id, category_id)
);

create table operator_skill (
    operator_id uuid not null references operator (id),
    skill_id    uuid not null references skill (id),
    primary key (operator_id, skill_id)
);

create table work_shift (
    id          uuid primary key,
    tenant_id   uuid        not null references tenant (id),
    created_at  timestamp with time zone not null,
    operator_id uuid        not null references operator (id),
    location_id uuid        not null references location (id),
    day_of_week varchar(10) not null,
    starts_at   time        not null,
    ends_at     time        not null
);

create table absence (
    id          uuid primary key,
    tenant_id   uuid        not null references tenant (id),
    created_at  timestamp with time zone not null,
    operator_id uuid        not null references operator (id),
    starts_at   timestamp with time zone not null,
    ends_at     timestamp with time zone not null,
    type        varchar(20) not null,
    approved    boolean     not null
);
create index ix_absence_operator on absence (operator_id, starts_at);

-- =====================================================================
-- AGENDA - prenotazioni
-- =====================================================================
create table booking_rules (
    id                            uuid primary key,
    tenant_id                     uuid    not null references tenant (id),
    created_at                    timestamp with time zone not null,
    location_id                   uuid references location (id),
    rejection_window_minutes      integer not null,
    min_booking_notice_minutes    integer not null,
    min_cancellation_notice_hours integer not null,
    max_advance_days              integer not null,
    proposed_operators            integer not null,
    slot_granularity_minutes      integer not null,
    no_show_block_threshold       integer not null,
    reconfirmation_days_before    integer not null
);

create table recurring_series (
    id             uuid primary key,
    tenant_id      uuid    not null references tenant (id),
    created_at     timestamp with time zone not null,
    customer_id    uuid    not null references customer (id),
    location_id    uuid    not null references location (id),
    operator_id    uuid    not null references operator (id),
    interval_weeks integer not null,
    start_date     date    not null,
    start_time     time    not null,
    end_date       date
);

create table recurring_series_service (
    series_id  uuid not null references recurring_series (id),
    service_id uuid not null references service_offering (id),
    primary key (series_id, service_id)
);

create table appointment (
    id               uuid primary key,
    tenant_id        uuid        not null references tenant (id),
    created_at       timestamp with time zone not null,
    customer_id      uuid        not null references customer (id),
    location_id      uuid        not null references location (id),
    operator_id      uuid        not null references operator (id),
    starts_at        timestamp with time zone not null,
    ends_at          timestamp with time zone not null,
    status           varchar(20) not null,
    channel          varchar(20) not null,
    rejectable_until timestamp with time zone,
    rejection_reason varchar(500),
    forced           boolean     not null,
    series_id        uuid references recurring_series (id),
    version          bigint      not null
);
create index ix_appointment_operator_time on appointment (operator_id, starts_at);
create index ix_appointment_customer on appointment (customer_id);

create table appointment_line (
    appointment_id   uuid           not null references appointment (id),
    position         integer        not null,
    service_id       uuid           not null,
    service_name     varchar(150)   not null,
    duration_minutes integer        not null,
    price            numeric(10, 2) not null,
    primary key (appointment_id, position)
);

create table waiting_list_entry (
    id          uuid primary key,
    tenant_id   uuid        not null references tenant (id),
    created_at  timestamp with time zone not null,
    customer_id uuid        not null references customer (id),
    location_id uuid        not null references location (id),
    wanted_date date        not null,
    from_time   time,
    to_time     time,
    status      varchar(20) not null
);
create index ix_waiting_list on waiting_list_entry (location_id, wanted_date, status);
