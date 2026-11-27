-- F3. Khách chi tiêu cao (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
SELECT c.id, c.full_name, c.email, SUM(b.total_amount) AS total_spent
FROM customers c
JOIN bookings b ON c.id = b.customer_id
WHERE b.status = 'CONFIRMED'
GROUP BY c.id, c.full_name, c.email
HAVING SUM(b.total_amount) >= 500000
ORDER BY total_spent DESC, c.id ASC;
