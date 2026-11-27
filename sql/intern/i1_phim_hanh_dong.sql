-- I1. Phim thể loại ACTION (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
SELECT id, title, genre, duration_min, age_rating, release_date
FROM movies
WHERE genre = 'ACTION'
ORDER BY id ASC;
