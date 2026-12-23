-- Scatti di anzianita': regola del contratto nazionale e data da cui contano per una persona.
alter table workforce_agreement add column seniority_months integer;
alter table workforce_agreement add column seniority_max_steps integer;

create table workforce_agreement_step (
    agreement_id uuid           not null references workforce_agreement (id) on delete cascade,
    level_code   varchar(20)    not null,
    amount       numeric(10, 2) not null,
    primary key (agreement_id, level_code)
);

-- Vuota: contano dal primo contratto della persona.
alter table workforce_contract add column seniority_from date;

-- Regole dei tre contratti proposti da Orbita, per chi li ha gia' aggiunti.
update workforce_agreement set seniority_months = 24, seniority_max_steps = 5 where name = 'Metalmeccanica industria';
update workforce_agreement set seniority_months = 36, seniority_max_steps = 10 where name = 'Commercio (Confcommercio)';
update workforce_agreement set seniority_months = 24, seniority_max_steps = 5 where name = 'Acconciatura ed estetica (artigianato)';

insert into workforce_agreement_step (agreement_id, level_code, amount)
select a.id, s.level_code, s.amount
from workforce_agreement a
join (values
    ('Metalmeccanica industria', 'D1', 21.59),
    ('Metalmeccanica industria', 'D2', 25.05),
    ('Metalmeccanica industria', 'C1', 25.05),
    ('Metalmeccanica industria', 'C2', 26.75),
    ('Metalmeccanica industria', 'C3', 29.64),
    ('Metalmeccanica industria', 'B1', 32.43),
    ('Metalmeccanica industria', 'B2', 36.41),
    ('Metalmeccanica industria', 'B3', 40.96),
    ('Metalmeccanica industria', 'A1', 40.96),
    ('Commercio (Confcommercio)', 'Quadri', 25.46),
    ('Commercio (Confcommercio)', 'I', 24.84),
    ('Commercio (Confcommercio)', 'II', 22.83),
    ('Commercio (Confcommercio)', 'III', 21.95),
    ('Commercio (Confcommercio)', 'IV', 20.66),
    ('Commercio (Confcommercio)', 'V', 20.30),
    ('Commercio (Confcommercio)', 'VI', 19.73),
    ('Commercio (Confcommercio)', 'VII', 19.47),
    ('Acconciatura ed estetica (artigianato)', '1', 9.30),
    ('Acconciatura ed estetica (artigianato)', '2', 8.26),
    ('Acconciatura ed estetica (artigianato)', '3', 7.75),
    ('Acconciatura ed estetica (artigianato)', '4', 7.23)
) as s (agreement_name, level_code, amount) on s.agreement_name = a.name
where exists (
    select 1 from workforce_agreement_minimum m where m.agreement_id = a.id and m.level_code = s.level_code
);
