-- Demo data. Codes resemble outpatient billing codes; descriptions and prices are fictitious.
insert into catalog_item (code, description, price_cents, valid_from, valid_to, max_per_quarter) values
    ('03000', 'Versichertenpauschale (Demo)',            1234, '2026-01-01', null,         1),
    ('03230', 'Problemorientiertes Gespraech (Demo)',     1450, '2026-01-01', null,         4),
    ('03321', 'Belastungs-EKG (Demo)',                    2580, '2026-01-01', null,         2),
    ('03335', 'Orientierende Audiometrie (Demo)',          890, '2026-01-01', '2026-10-31', 1),
    ('32025', 'Laborpauschale Glukose (Demo)',             160, '2026-01-01', null,        10);
