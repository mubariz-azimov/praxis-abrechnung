-- Publish the seed data once, so consumers can build their replica from the start.
insert into outbox_event (id, aggregate_id, topic, event_type, payload, created_at)
select gen_random_uuid(),
       code,
       'catalog.item-changed',
       'CatalogItemChanged',
       json_build_object(
           'eventId', gen_random_uuid(),
           'eventType', 'CatalogItemChanged',
           'schemaVersion', 1,
           'occurredAt', to_char(now() at time zone 'utc', 'YYYY-MM-DD"T"HH24:MI:SS"Z"'),
           'payload', json_build_object(
               'code', code,
               'description', description,
               'priceCents', price_cents,
               'validFrom', valid_from,
               'validTo', valid_to,
               'maxPerQuarter', max_per_quarter,
               'version', version))::text,
       now()
from catalog_item;
