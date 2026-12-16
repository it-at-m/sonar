alter table abrechnung
    add column verwaltungsgebuehr numeric(5, 2);

update abrechnung
   set verwaltungsgebuehr = 42;

alter table abrechnung
    alter column verwaltungsgebuehr set not null;
