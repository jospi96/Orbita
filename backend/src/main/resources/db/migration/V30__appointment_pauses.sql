-- Tempi di posa: le fasi dell'appuntamento, in minuti; negative quando l'operatore e' libero (es. 30,-30,15).
-- Nulla = l'operatore e' occupato per tutta la durata, come negli appuntamenti gia' presenti.
alter table appointment_line add column phases varchar(500);
alter table appointment add column has_pause boolean default false not null;
