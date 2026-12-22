-- Una sede chiusa non si propone piu' in agenda, nelle prenotazioni e nei turni, ma restano i suoi dati.
alter table location add column active boolean not null default true;
