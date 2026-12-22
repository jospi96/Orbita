-- Risposte automatiche alle domande standard nella chat "Domande".
alter table support_message add column automatic boolean default false not null;
-- Il cliente ha chiesto una persona: l'assistente non risponde piu'.
alter table support_request add column operator_requested boolean default false not null;
alter table support_settings add column assistant_enabled boolean default true not null;
-- Quello che l'azienda vuole far sapere all'assistente: parcheggio, pagamenti accettati, ...
alter table support_settings add column assistant_notes varchar(3000);
