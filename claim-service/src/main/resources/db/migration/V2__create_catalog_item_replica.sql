-- Local, eventually consistent copy of the catalogue (ADR-0004). version = event version.
create table catalog_item_replica (
    code            varchar(5) primary key,
    price_cents     bigint     not null,
    valid_from      date       not null,
    valid_to        date,
    max_per_quarter int        not null,
    version         bigint     not null
);
