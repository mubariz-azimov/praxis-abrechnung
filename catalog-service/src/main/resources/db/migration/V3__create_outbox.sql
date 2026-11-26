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
