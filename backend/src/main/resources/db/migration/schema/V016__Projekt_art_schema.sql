alter table projekt
    add column projekt_art varchar(20);

update projekt
   set projekt_art = case
           when exists (select 1
                          from abrechnung
                          join abrechnung_mast
                            on abrechnung_mast.abrechnung_id = abrechnung.id
                         where abrechnung.projekt_id = projekt.id)
            and not exists (select 1
                              from abrechnung
                              join abrechnung_position
                                on abrechnung_position.abrechnung_id = abrechnung.id
                             where abrechnung.projekt_id = projekt.id)
           then 'UEBERSPANNUNG'
           else 'FLAECHE'
       end;

alter table projekt
    alter column projekt_art set not null;
