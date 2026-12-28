-- Fictitious demo catalogue.
INSERT INTO product (sku, name, color, size, price_cents) VALUES
    ('TEE-SAND-M',  'Everyday Tee',    'Sand',     'M',  1800),
    ('TEE-INK-L',   'Everyday Tee',    'Ink',      'L',  1800),
    ('HOOD-MOSS-M', 'Weekend Hoodie',  'Moss',     'M',  4900),
    ('JEAN-BLUE-32','Straight Jeans',  'Washed blue', '32', 5900),
    ('CAP-CLAY-U',  'Canvas Cap',      'Clay',     'One size', 1500),
    ('JKT-NAVY-M',  'Field Jacket',    'Navy',     'M',  8900);
INSERT INTO stock (sku, available) VALUES
    ('TEE-SAND-M', 25), ('TEE-INK-L', 18), ('HOOD-MOSS-M', 8),
    ('JEAN-BLUE-32', 12), ('CAP-CLAY-U', 30), ('JKT-NAVY-M', 2);
