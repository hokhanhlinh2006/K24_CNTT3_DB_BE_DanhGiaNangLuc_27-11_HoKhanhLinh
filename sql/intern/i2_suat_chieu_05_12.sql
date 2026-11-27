-- I2. Suất chiếu ngày 05/12/2026 còn từ 20 ghế (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
SELECT id, movie_id, room_id, start_time, price, available_seats
FROM showtimes
WHERE start_time >= '2026-12-05 00:00:00'
  AND start_time < '2026-12-06 00:00:00'
  AND available_seats >= 20
ORDER BY start_time ASC, id ASC;
