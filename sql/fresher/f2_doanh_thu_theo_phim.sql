-- F2. Doanh thu theo phim (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
SELECT m.id, m.title, COALESCE(SUM(b.total_amount), 0) AS total_revenue
FROM movies m
LEFT JOIN showtimes s ON m.id = s.movie_id
LEFT JOIN bookings b ON s.id = b.showtime_id AND b.status = 'CONFIRMED'
GROUP BY m.id, m.title
ORDER BY total_revenue DESC, m.id ASC;
