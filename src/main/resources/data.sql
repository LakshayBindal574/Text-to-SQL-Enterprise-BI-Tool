INSERT INTO customers (cust_id, company_name, region, created_at) VALUES
    (1, 'Northstar Labs', 'North America', DATE '2024-01-15'),
    (2, 'Blue River Trading', 'Europe', DATE '2024-02-02'),
    (3, 'Sakura Retail Group', 'APAC', DATE '2024-03-20'),
    (4, 'Cedar & Stone', 'North America', DATE '2024-04-11'),
    (5, 'Meridian Health', 'Europe', DATE '2024-05-04');

INSERT INTO orders (order_id, cust_id, order_date, net_amt, status) VALUES
    (1001, 1, DATE '2026-01-12', 320.00, 'PAID'),
    (1002, 1, DATE '2026-02-08', 275.50, 'PAID'),
    (1003, 2, DATE '2026-01-21', 840.00, 'PAID'),
    (1004, 2, DATE '2026-03-17', 120.00, 'PENDING'),
    (1005, 3, DATE '2026-02-14', 610.25, 'PAID'),
    (1006, 3, DATE '2026-04-03', 199.99, 'PAID'),
    (1007, 4, DATE '2026-03-22', 145.00, 'PAID'),
    (1008, 5, DATE '2026-04-19', 990.00, 'PAID'),
    (1009, 5, DATE '2026-05-09', 450.00, 'CANCELLED'),
    (1010, 1, DATE '2026-05-18', 180.00, 'PAID');