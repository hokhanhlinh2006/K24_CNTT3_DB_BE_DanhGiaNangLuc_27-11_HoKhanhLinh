-- I3. Vé đã xác nhận của khách an.nguyen@example.com (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
SELECT b.id, b.customer_id, b.showtime_id, b.quantity, b.total_amount, b.status, b.payment_ref, b.created_at
FROM bookings b
JOIN customers c ON b.customer_id = c.id
WHERE c.email = 'an.nguyen@example.com'
  AND b.status = 'CONFIRMED'
ORDER BY b.id ASC;
