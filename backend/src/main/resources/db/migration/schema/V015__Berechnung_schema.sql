create table berechnung (
    id uuid not null,
    abrechnung_id uuid not null,
    abrechnungszeitraum_von date not null,
    abrechnungszeitraum_bis date not null,
    gebuehr_flaechen numeric(12, 2) not null,
    gebuehr_ueberspannungen numeric(12, 2) not null,
    gebuehr_verwaltung numeric(12, 2) not null,
    gebuehr_gesamt numeric(12, 2) not null,
    gebuehr_zahlung numeric(12, 2) not null,
    primary key (id)
);

create table berechnung_flaechenabschnitt (
    id uuid not null,
    berechnung_id uuid not null,
    sort_order integer not null,
    woche_beginn integer not null,
    woche_ende integer not null,
    woche_dauer integer not null,
    gebuehr numeric(12, 2) not null,
    primary key (id)
);

create table berechnung_flaechenposten (
    id uuid not null,
    flaechenabschnitt_id uuid not null,
    sort_order integer not null,
    gebuehrenstufe varchar(50) not null,
    zeitindex varchar(50) not null,
    aufschlag50prozent boolean not null,
    flaeche_qm integer not null,
    gebuehr numeric(12, 2) not null,
    primary key (id)
);

create table berechnung_flaechenverteilung (
    id uuid not null,
    flaechenposten_id uuid not null,
    sort_order integer not null,
    nutzungsobjekt_id uuid not null,
    flaeche_qm numeric(12, 2) not null,
    primary key (id)
);

create table berechnung_ueberspannungsadresse (
    id uuid not null,
    berechnung_id uuid not null,
    sort_order integer not null,
    nutzungsobjekt_id uuid not null,
    gebuehr numeric(12, 2) not null,
    primary key (id)
);

create table berechnung_ueberspannungsabschnitt (
    id uuid not null,
    ueberspannungsadresse_id uuid not null,
    sort_order integer not null,
    monat_beginn integer not null,
    monat_ende integer not null,
    monat_dauer integer not null,
    gebuehr numeric(12, 2) not null,
    primary key (id)
);

create table berechnung_mastposten (
    id uuid not null,
    ueberspannungsabschnitt_id uuid not null,
    sort_order integer not null,
    gebuehrenstufe varchar(50) not null,
    zeitindex varchar(50) not null,
    gebuehr numeric(12, 2) not null,
    primary key (id)
);

alter table berechnung
    add constraint fk_berechnung__abrechnung_id
    foreign key (abrechnung_id) references abrechnung (id);

alter table berechnung
    add constraint uq_berechnung__abrechnung_id
    unique (abrechnung_id);

alter table berechnung_flaechenabschnitt
    add constraint fk_berechnung_flaechenabschnitt__berechnung_id
    foreign key (berechnung_id) references berechnung (id);

alter table berechnung_flaechenposten
    add constraint fk_berechnung_flaechenposten__flaechenabschnitt_id
    foreign key (flaechenabschnitt_id) references berechnung_flaechenabschnitt (id);

alter table berechnung_flaechenverteilung
    add constraint fk_berechnung_flaechenverteilung__flaechenposten_id
    foreign key (flaechenposten_id) references berechnung_flaechenposten (id);

alter table berechnung_flaechenverteilung
    add constraint fk_berechnung_flaechenverteilung__nutzungsobjekt_id
    foreign key (nutzungsobjekt_id) references nutzungsobjekt (id);

alter table berechnung_ueberspannungsadresse
    add constraint fk_berechnung_ueberspannungsadresse__berechnung_id
    foreign key (berechnung_id) references berechnung (id);

alter table berechnung_ueberspannungsadresse
    add constraint fk_berechnung_ueberspannungsadresse__nutzungsobjekt_id
    foreign key (nutzungsobjekt_id) references nutzungsobjekt (id);

alter table berechnung_ueberspannungsabschnitt
    add constraint fk_berechnung_ueberspannungsabschnitt__ueberspannungsadresse_id
    foreign key (ueberspannungsadresse_id) references berechnung_ueberspannungsadresse (id);

alter table berechnung_mastposten
    add constraint fk_berechnung_mastposten__ueberspannungsabschnitt_id
    foreign key (ueberspannungsabschnitt_id) references berechnung_ueberspannungsabschnitt (id);
