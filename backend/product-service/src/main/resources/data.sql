INSERT INTO products (name, description, price, stock, image_url, category, created_at, updated_at)
SELECT 'Keyboard', 'Mechanical gaming keyboard', 9500.00, 10, NULL, 'Accessories', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = 'Keyboard');
