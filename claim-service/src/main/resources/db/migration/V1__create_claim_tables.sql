create table claim (
    id                uuid         primary key,
    practice_id       varchar(100) not null,
    practice_email    varchar(200) not null,
    patient_pseudonym varchar(64)  not null,
    quarter           varchar(7)   not null,
    status            varchar(20)  not null,
    created_at        timestamptz  not null,
    version           bigint       not null default 0
);
-- Reviewer list (status filter, newest first) and practice list (own claims).
create index idx_claim_status_created on claim (status, created_at desc);
create index idx_claim_practice_created on claim (practice_id, created_at desc);

create table claim_item (
    id                 uuid       primary key,
    claim_id           uuid       not null references claim (id),
    service_code       varchar(5) not null,
    quantity           int        not null check (quantity >= 1),
    treatment_date     date       not null,
    frozen_price_cents bigint,
    position           int        not null
);
create index idx_claim_item_claim on claim_item (claim_id);

-- Audit trail: append-only.
create table claim_status_history (
    id          uuid         primary key,
    claim_id    uuid         not null references claim (id),
    from_status varchar(20),
    to_status   varchar(20)  not null,
    changed_by  varchar(100) not null,
    changed_at  timestamptz  not null,
    reason      varchar(500)
);
create index idx_claim_history_claim on claim_status_history (claim_id);

create table idempotency_record (
    idempotency_key varchar(100) primary key,
    claim_id        uuid         not null references claim (id),
    created_at      timestamptz  not null
);

create table outbox_event (
    id           uuid         primary key,
    aggregate_id varchar(100) not null,
    topic        varchar(200) not null,
    event_type   varchar(100) not null,
    payload      text         not null,
    traceparent  varchar(100),
    created_at   timestamptz  not null,
    published_at timestamptz
);
-- Partial index: the relay only looks at unpublished rows.
create index idx_outbox_unpublished on outbox_event (created_at) where published_at is null;
