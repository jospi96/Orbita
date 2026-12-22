-- Impegno previsto di una persona su una riga di commessa, per sapere chi e' libero. Nullo = dal budget.
alter table consulting_project_line add column allocation_percent integer;
