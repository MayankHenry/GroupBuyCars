-- Seed catalog for development. Prices are ROUGH PLACEHOLDERS (INR, ex-showroom),
-- not official figures. Replace with values from manufacturer websites before demoing.

INSERT INTO brands (name) VALUES ('Hyundai'), ('Tata'), ('Maruti Suzuki'), ('Kia'), ('Mahindra');

INSERT INTO car_models (brand_id, name, body_type, seating)
SELECT b.id, m.name, m.body_type, m.seating
FROM (VALUES
    ('Hyundai',       'Creta',   'SUV',       5),
    ('Hyundai',       'Venue',   'SUV',       5),
    ('Tata',          'Nexon',   'SUV',       5),
    ('Tata',          'Punch',   'SUV',       5),
    ('Maruti Suzuki', 'Brezza',  'SUV',       5),
    ('Maruti Suzuki', 'Swift',   'Hatchback', 5),
    ('Kia',           'Seltos',  'SUV',       5),
    ('Mahindra',      'XUV 3XO', 'SUV',       5)
) AS m(brand, name, body_type, seating)
JOIN brands b ON b.name = m.brand;

INSERT INTO variants (model_id, name, fuel_type, transmission, ex_showroom_price)
SELECT cm.id, v.name, v.fuel, v.trans, v.price
FROM (VALUES
    ('Creta',   'EX',       'PETROL', 'MANUAL',    1100000),
    ('Creta',   'S',        'PETROL', 'MANUAL',    1250000),
    ('Creta',   'SX',       'PETROL', 'MANUAL',    1500000),
    ('Creta',   'SX',       'DIESEL', 'AUTOMATIC', 1950000),
    ('Venue',   'S',        'PETROL', 'MANUAL',     900000),
    ('Venue',   'SX',       'PETROL', 'MANUAL',    1100000),
    ('Nexon',   'Smart',    'PETROL', 'MANUAL',     800000),
    ('Nexon',   'Creative', 'PETROL', 'MANUAL',    1100000),
    ('Nexon',   'Creative', 'DIESEL', 'AUTOMATIC', 1450000),
    ('Punch',   'Pure',     'PETROL', 'MANUAL',     600000),
    ('Punch',   'Adventure','PETROL', 'MANUAL',     750000),
    ('Brezza',  'LXi',      'PETROL', 'MANUAL',     850000),
    ('Brezza',  'ZXi',      'PETROL', 'AUTOMATIC', 1200000),
    ('Swift',   'LXi',      'PETROL', 'MANUAL',     650000),
    ('Swift',   'ZXi',      'PETROL', 'AUTOMATIC',  800000),
    ('Seltos',  'HTK',      'PETROL', 'MANUAL',    1150000),
    ('Seltos',  'HTX',      'PETROL', 'MANUAL',    1500000),
    ('XUV 3XO', 'MX1',      'PETROL', 'MANUAL',     800000),
    ('XUV 3XO', 'AX5',      'PETROL', 'AUTOMATIC', 1300000)
) AS v(model, name, fuel, trans, price)
JOIN car_models cm ON cm.name = v.model;
