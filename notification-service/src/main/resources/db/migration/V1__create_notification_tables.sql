-- Idempotent consumer: the primary key rejects a second insert of the same event.
create table processed_event (
    event_id     uuid        primary key,
    processed_at timestamptz not null
);

create table dead_letter_event (
    id              uuid         primary key,
    topic           varchar(200) not null,
    kafka_partition int,
    kafka_offset    bigint,
    message_key     varchar(200),
    payload         text,
    error           text,
    attempts        int          not null,
    failed_at       timestamptz  not null
);
