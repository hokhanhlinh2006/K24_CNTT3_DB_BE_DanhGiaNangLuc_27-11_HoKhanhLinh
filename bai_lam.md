# Bài làm CinemaBox – Database + Backend

Họ tên:
Mã sinh viên:
Lớp:

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [x] I1  - [x] I2  - [x] I3  - [x] Endpoint GET /api/showtimes/{id}
- [x] F1  - [x] F2  - [x] F3  - [x] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có):

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

1. **Phương pháp lựa chọn**: Sử dụng cơ chế Khóa bi quan (**Pessimistic Lock** - `PESSIMISTIC_WRITE`) thông qua Spring Data JPA và câu lệnh SQL `SELECT ... FOR UPDATE` trên đúng bản ghi `Showtime` đang được đặt vé (`showtimeRepository.findByIdForUpdate(showtimeId)`).
2. **Vì sao chọn**: Trong kịch bản đặt vé xem phim có tính cạnh tranh ghế cao (nhiều người cùng tranh một suất chiếu), Optimistic Lock sẽ gây ra hàng loạt lỗi `OptimisticLockException` và khiến nhiều request bị hủy oan uổng hoặc phải retry phức tạp. Pessimistic Lock giúp xếp hàng (serialize) các transaction tác động vào cùng một suất chiếu, đảm bảo mỗi luồng đọc được dữ liệu `available_seats` mới nhất, kiểm tra chính xác điều kiện còn ghế rồi mới cập nhật, đồng thời các suất chiếu khác nhau vẫn chạy hoàn toàn độc lập và song song.
3. **Cách kiểm chứng**: Đã kiểm chứng thực tế bằng kiểm thử tự động đa luồng `testNhieuRequestDongThoi_ChongBanVuotGhe` trong lớp `BookingTest` sử dụng `ExecutorService` (20 luồng) và `CountDownLatch` cùng tranh mua 10 vé. Kết quả: chính xác 10 request thành công (201 Created), 10 request thất bại (409 NOT_ENOUGH_SEATS), số ghế còn lại là 0, không bao giờ bị âm ghế hay vượt số lượng bán.

### Cách bạn hoàn tác khi thanh toán lỗi

1. **Cơ chế hoàn tác**: Toàn bộ nghiệp vụ đặt vé trong `BookingService.createBooking` được đặt trong một Transaction của Spring với chú thích `@Transactional`.
2. **Quy trình hoạt động**: 
   - Sau khi giữ Pessimistic Lock và kiểm tra đủ ghế, hệ thống gọi cổng thanh toán `PaymentGateway.charge(customerId, totalAmount)`.
   - Nếu thanh toán thất bại (ví dụ số tiền > 1.000.000đ do giới hạn của `FakePaymentGateway`), cổng thanh toán sẽ ném ra `PaymentFailedException` (là một `RuntimeException`).
   - Do ngoại lệ này không bị nuốt (bắt nuốt), Spring Transaction Interceptor sẽ tự động kích hoạt **Rollback toàn bộ Transaction**: bản ghi `Booking` sẽ không được lưu vào CSDL, và cập nhật trừ `available_seats` trên `Showtime` bị hủy bỏ hoàn toàn, trả lại trạng thái nguyên vẹn ban đầu.
   - Ngoại lệ được chuyển tiếp tới `GlobalExceptionHandler` để trả về phản hồi chuẩn REST: HTTP `402 Payment Required` với cấu trúc `ApiError` (`error = "PAYMENT_FAILED"`).
3. **Cách kiểm chứng**: Đã kiểm chứng bằng test case `testThanhToanThatBai_TraVe402_GheKhongDoiVaKhongCoBooking` và `testDongThoi_CoCaThanhToanThanhCongVaThatBai` trong `BookingTest`. Kết quả: API trả về HTTP 402, số ghế trước và sau request không hề suy giảm, CSDL không tồn tại bất kỳ booking CONFIRMED ảo nào.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

Tên lớp: `vn.rikkei.cinemabox.BookingTest` (12 test case, kết hợp cùng 2 test của `TuKiemTraTest` thành 14/14 tests PASS 100%):

1. `testDatVeThanhCong_TruGheVaCoPaymentRef`: Kiểm tra đặt vé thành công với khách STANDARD, trả về HTTP 201, trừ đúng 2 ghế và có `paymentRef` bắt đầu bằng `PAY-`.
2. `testKhachGold_DuocGiam10PhanTram`: Kiểm tra khách hàng hạng `GOLD` được áp dụng giảm giá 10% và làm tròn xuống chính xác đến đơn vị đồng.
3. `testQuantityKhongHopLe_TraVe400`: Kiểm tra validation dữ liệu đầu vào: số lượng vé = 0, vé = 11, hoặc thiếu `customerId` đều trả về HTTP 400 `VALIDATION_FAILED` kèm danh sách chi tiết `field`.
4. `testKhachHangKhongTonTai_TraVe404`: Kiểm tra đặt vé với khách hàng không tồn tại (`id = 999999`) trả về HTTP 404 `NOT_FOUND`.
5. `testSuatChieuKhongTonTai_TraVe404`: Kiểm tra đặt vé với suất chiếu không tồn tại trả về HTTP 404 `NOT_FOUND`.
6. `testKhongDuGhe_TraVe409`: Kiểm tra khi số ghế yêu cầu lớn hơn số ghế khả dụng của suất chiếu thì trả về HTTP 409 `NOT_ENOUGH_SEATS`, không trừ ghế và không sinh booking.
7. `testThanhToanThatBai_TraVe402_GheKhongDoiVaKhongCoBooking`: Kiểm tra thanh toán vượt hạn mức 1.000.000đ của FakePaymentGateway, API trả về HTTP 402 `PAYMENT_FAILED`, transaction rollback giữ nguyên số ghế ban đầu.
8. `testNhieuRequestDongThoi_ChongBanVuotGhe`: Kiểm tra chống bán vượt số ghế dưới tải đồng thời (20 luồng đồng thời tranh mua 10 vé với `CountDownLatch`), đảm bảo số ghế không âm, đúng 10 giao dịch thành công và 10 giao dịch báo hết ghế, bảo toàn bất biến: Ghế ban đầu = Ghế còn lại + Tổng vé đã bán.
9. `testHuyVeThanhCong_HoanLaiGhe` (Nâng cao A): Kiểm tra API hủy vé `POST /api/bookings/{id}/cancel` chuyển trạng thái sang `CANCELLED`, hoàn lại số ghế cho suất chiếu và trả HTTP 200.
10. `testHuyVeHaiLan_TraVe409InvalidState` (Nâng cao A): Kiểm tra ngăn chặn việc hủy vé 2 lần, lần 2 trả HTTP 409 `INVALID_STATE` và không được cộng dồn ghế lần thứ hai.
11. `testHuyVeKhongTonTai_TraVe404` (Nâng cao A): Kiểm tra hủy vé không tồn tại trả HTTP 404 `NOT_FOUND`.
12. `testDongThoi_CoCaThanhToanThanhCongVaThatBai` (Nâng cao C): Kiểm tra môi trường concurrency có sự đan xen giữa các giao dịch thanh toán thành công và thanh toán thất bại, đảm bảo các giao dịch thất bại không chiếm giữ hoặc làm sai lệch số ghế.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Cách thiết kế API đặt vé chống race condition bán vượt số ghế khi hàng trăm người truy cập cùng lúc | Sử dụng `@Lock(LockModeType.PESSIMISTIC_WRITE)` trên phương thức tìm kiếm suất chiếu của `ShowtimeRepository` để phát sinh câu lệnh SQL `SELECT ... FOR UPDATE` khóa bản ghi cấp độ dòng (row-level lock) trong suốt transaction. | **Giữ lại**: Đây là giải pháp triệt để, an toàn nhất cho bài toán đặt vé cạnh tranh cao, không bị deadlock giữa các suất chiếu khác nhau và tương thích hoàn hảo với H2/MySQL. |
| 2 | Cách đảm bảo hoàn tác số ghế khi cổng thanh toán ngoài ném `PaymentFailedException` | Bao bọc toàn bộ phương thức trong `@Transactional`, không dùng try-catch để nuốt ngoại lệ mà để `PaymentFailedException` bắn ra ngoài cho Spring Transaction Manager tự động rollback DB, sau đó xử lý tại `@RestControllerAdvice`. | **Giữ lại**: Đảm bảo đúng nguyên lý ACID của Transaction, tránh tình trạng "nuốt ngoại lệ" khiến dữ liệu đã bị cập nhật sai lệch vẫn commit vào database. |
| 3 | Cách viết kiểm thử đồng thời (Concurrency Test) bằng JUnit 5 mà không bị phụ thuộc vào thứ tự chạy hoặc dữ liệu sẵn có | Tạo một `Showtime` mới độc lập trong phương thức test, dùng `ExecutorService` kết hợp với 2 `CountDownLatch` (một chốt để đồng loạt xuất phát, một chốt để đợi hoàn thành) và `AtomicInteger` để đếm kết quả. | **Giữ lại**: Giúp test chạy nhanh (chỉ mất ~3 giây), không dùng sleep tuỳ tiện, không bị ảnh hưởng bởi dữ liệu có sẵn của bài thi và xác thực chính xác kết quả kiểm thử concurrency. |
