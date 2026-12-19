-- Un cliente e' identificato da telefono + nome + cognome (senza distinzione di maiuscole) nel
-- suo tenant. Finora nessun vincolo lo garantiva: due richieste parallele (per esempio un doppio
-- clic su "Conferma") potevano creare due righe uguali.

alter table customer add column match_key varchar(201);

update customer set match_key = lower(trim(first_name)) || '|' || lower(trim(last_name));

-- Unisce i doppioni gia' presenti: tiene il cliente piu' vecchio e sposta su di lui i
-- riferimenti. E' una riparazione una tantum dei dati, per questo tocca tabelle di altri moduli.
create table customer_merge as
select c.id as duplicate_id,
       (select k.id
          from customer k
         where k.tenant_id = c.tenant_id
           and k.phone = c.phone
           and k.match_key = c.match_key
         order by k.created_at, k.id
         limit 1) as keep_id
  from customer c;

delete from customer_merge where duplicate_id = keep_id;

update appointment
   set customer_id = (select m.keep_id from customer_merge m where m.duplicate_id = appointment.customer_id)
 where customer_id in (select duplicate_id from customer_merge);

update recurring_series
   set customer_id = (select m.keep_id from customer_merge m where m.duplicate_id = recurring_series.customer_id)
 where customer_id in (select duplicate_id from customer_merge);

update waiting_list_entry
   set customer_id = (select m.keep_id from customer_merge m where m.duplicate_id = waiting_list_entry.customer_id)
 where customer_id in (select duplicate_id from customer_merge);

update notification
   set customer_id = (select m.keep_id from customer_merge m where m.duplicate_id = notification.customer_id)
 where customer_id in (select duplicate_id from customer_merge);

delete from customer where id in (select duplicate_id from customer_merge);

drop table customer_merge;

alter table customer alter column match_key set not null;

alter table customer add constraint uq_customer_identity unique (tenant_id, phone, match_key);

-- Il vincolo unico parte da (tenant_id, phone): il vecchio indice non serve piu'.
drop index ix_customer_phone;
