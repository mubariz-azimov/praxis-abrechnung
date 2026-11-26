create table app_user (
    username      varchar(100) primary key,
    password_hash varchar(100) not null,
    role          varchar(20)  not null,
    email         varchar(200) not null
);

create table refresh_token (
    id         uuid         primary key,
    token_hash varchar(64)  not null unique, -- SHA-256 hex; the token itself is never stored
    family_id  uuid         not null,
    username   varchar(100) not null references app_user (username),
    expires_at timestamptz  not null,
    used_at    timestamptz,
    revoked_at timestamptz,
    created_at timestamptz  not null
);
create index idx_refresh_token_family on refresh_token (family_id);
