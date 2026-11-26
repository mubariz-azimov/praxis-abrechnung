create table catalog_item (
    code            varchar(5)   primary key,
    description     varchar(200) not null,
    price_cents     bigint       not null check (price_cents >= 0),
    valid_from      date         not null,
    valid_to        date,
    max_per_quarter int          not null check (max_per_quarter >= 1),
    version         bigint       not null default 0
);
