-- Solo PostgreSQL: durante la posa l'operatore puo' servire un altro cliente, quindi il vincolo del database
-- vale tra gli appuntamenti senza posa. Per gli altri resta il controllo fatto con l'operatore bloccato.
alter table appointment drop constraint ex_appointment_operator_overlap;
alter table appointment
    add constraint ex_appointment_operator_overlap
    exclude using gist (operator_id with =, tstzrange(starts_at, ends_at) with &&)
    where (status in ('CONFIRMED', 'RECONFIRMED') and not forced and not has_pause);
