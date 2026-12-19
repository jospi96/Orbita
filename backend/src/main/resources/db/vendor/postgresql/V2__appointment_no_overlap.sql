-- Solo PostgreSQL: impedisce a livello di database due appuntamenti attivi e non forzati
-- sovrapposti per lo stesso operatore (RF-14), oltre al lock applicativo.
create extension if not exists btree_gist;

alter table appointment
    add constraint ex_appointment_operator_overlap
    exclude using gist (operator_id with =, tstzrange(starts_at, ends_at) with &&)
    where (status in ('CONFIRMED', 'RECONFIRMED') and not forced);
