-- System-defined platforms, available to every rider. rider_id NULL marks them as system-owned;
-- riders may create their own custom platforms alongside these but never modify these rows.
INSERT INTO platform (id, code, display_name, is_system, rider_id, created_at, updated_at, version) VALUES
    (gen_random_uuid(), 'SWIGGY',    'Swiggy',        TRUE, NULL, now(), now(), 0),
    (gen_random_uuid(), 'ZOMATO',    'Zomato',        TRUE, NULL, now(), now(), 0),
    (gen_random_uuid(), 'BLINKIT',   'Blinkit',       TRUE, NULL, now(), now(), 0),
    (gen_random_uuid(), 'ZEPTO',     'Zepto',         TRUE, NULL, now(), now(), 0),
    (gen_random_uuid(), 'INSTAMART', 'Swiggy Instamart', TRUE, NULL, now(), now(), 0),
    (gen_random_uuid(), 'RAPIDO',    'Rapido',        TRUE, NULL, now(), now(), 0),
    (gen_random_uuid(), 'UBER',      'Uber',          TRUE, NULL, now(), now(), 0),
    (gen_random_uuid(), 'OLA',       'Ola',           TRUE, NULL, now(), now(), 0),
    (gen_random_uuid(), 'DUNZO',     'Dunzo',         TRUE, NULL, now(), now(), 0),
    (gen_random_uuid(), 'BIGBASKET', 'BigBasket',     TRUE, NULL, now(), now(), 0),
    (gen_random_uuid(), 'OTHER',     'Other',         TRUE, NULL, now(), now(), 0);
