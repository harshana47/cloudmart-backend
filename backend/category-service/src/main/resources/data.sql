INSERT INTO categories (name, description, display_order)
SELECT 'Electronics', 'Phones, computers, audio, and smart devices', 1
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = 'Electronics');

INSERT INTO categories (name, description, display_order)
SELECT 'Accessories', 'Cables, adapters, peripherals, and add-ons', 2
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = 'Accessories');

INSERT INTO categories (name, description, display_order)
SELECT 'Home', 'Home items and everyday essentials', 3
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = 'Home');

INSERT INTO categories (name, description, display_order)
SELECT 'Fashion', 'Clothing, footwear, and wearable items', 4
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = 'Fashion');

INSERT INTO categories (name, description, display_order)
SELECT 'Books', 'Printed books, magazines, and reading material', 5
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = 'Books');
