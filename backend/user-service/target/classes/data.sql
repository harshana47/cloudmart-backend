INSERT INTO users (id, full_name, email, phone, city)
SELECT 101, 'Nadee Perera', 'nadee.perera@cloudmart.local', '+94 77 120 1101', 'Colombo'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE id = 101);

INSERT INTO users (id, full_name, email, phone, city)
SELECT 102, 'Kasun Silva', 'kasun.silva@cloudmart.local', '+94 77 120 1102', 'Gampaha'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE id = 102);

INSERT INTO users (id, full_name, email, phone, city)
SELECT 103, 'Ayesha Fernando', 'ayesha.fernando@cloudmart.local', '+94 77 120 1103', 'Kandy'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE id = 103);
