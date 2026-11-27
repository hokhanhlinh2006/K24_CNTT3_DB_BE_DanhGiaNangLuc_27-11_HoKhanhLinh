package vn.rikkei.cinemabox.booking;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;
import vn.rikkei.cinemabox.customer.Customer;
import vn.rikkei.cinemabox.customer.CustomerRepository;
import vn.rikkei.cinemabox.payment.PaymentGateway;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final ShowtimeRepository showtimeRepository;
    private final CustomerRepository customerRepository;
    private final PaymentGateway paymentGateway;

    public BookingService(BookingRepository bookingRepository,
                          ShowtimeRepository showtimeRepository,
                          CustomerRepository customerRepository,
                          PaymentGateway paymentGateway) {
        this.bookingRepository = bookingRepository;
        this.showtimeRepository = showtimeRepository;
        this.customerRepository = customerRepository;
        this.paymentGateway = paymentGateway;
    }

    /**
     * Đặt vé xem phim với cơ chế Pessimistic Lock để chống bán vượt số ghế khi nhiều người đặt cùng lúc.
     * Transaction bao bọc toàn bộ quá trình:
     * 1. Khóa suất chiếu (SELECT FOR UPDATE).
     * 2. Kiểm tra số ghế khả dụng.
     * 3. Tính tiền (áp dụng giảm 10% làm tròn xuống cho khách GOLD).
     * 4. Gọi cổng thanh toán. Nếu thanh toán lỗi, Spring tự động rollback toàn bộ transaction.
     * 5. Trừ ghế và lưu booking CONFIRMED.
     */
    @Transactional
    public BookingResponse createBooking(BookingRequest request) {
        // 1. Kiểm tra khách hàng tồn tại
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng id=" + request.customerId()));

        // 2. Khóa đúng bản ghi suất chiếu bằng Pessimistic Lock
        Showtime showtime = showtimeRepository.findByIdForUpdate(request.showtimeId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy suất chiếu id=" + request.showtimeId()));

        // 3. Kiểm tra số ghế khả dụng
        if (showtime.getAvailableSeats() < request.quantity()) {
            throw new NotEnoughSeatsException("Không đủ ghế trống: yêu cầu " + request.quantity()
                    + " nhưng chỉ còn " + showtime.getAvailableSeats());
        }

        // 4. Tính tiền
        long baseAmount = showtime.getPrice() * request.quantity();
        long totalAmount = baseAmount;
        if ("GOLD".equalsIgnoreCase(customer.getMemberLevel())) {
            totalAmount = (baseAmount * 90L) / 100L;
        }

        // 5. Thanh toán qua cổng thanh toán
        // Nếu ném PaymentFailedException, transaction tự động rollback, available_seats không bị trừ
        String paymentRef = paymentGateway.charge(customer.getId(), totalAmount);

        // 6. Trừ số ghế khả dụng
        showtime.setAvailableSeats(showtime.getAvailableSeats() - request.quantity());
        showtimeRepository.save(showtime);

        // 7. Tạo và lưu booking CONFIRMED
        Booking booking = new Booking();
        booking.setCustomer(customer);
        booking.setShowtime(showtime);
        booking.setQuantity(request.quantity());
        booking.setTotalAmount(totalAmount);
        booking.setStatus("CONFIRMED");
        booking.setPaymentRef(paymentRef);
        Booking savedBooking = bookingRepository.save(booking);

        return BookingResponse.from(savedBooking);
    }

    /**
     * Hủy vé đã xác nhận (Yêu cầu nâng cao A):
     * Khóa suất chiếu, hoàn lại số lượng ghế, chuyển trạng thái sang CANCELLED.
     */
    @Transactional
    public BookingResponse cancelBooking(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đặt vé id=" + bookingId));

        if ("CANCELLED".equalsIgnoreCase(booking.getStatus())) {
            throw new InvalidStateException("Đặt vé id=" + bookingId + " đã ở trạng thái CANCELLED");
        }

        // Khóa suất chiếu để hoàn lại số ghế một cách an toàn
        Showtime showtime = showtimeRepository.findByIdForUpdate(booking.getShowtime().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy suất chiếu id=" + booking.getShowtime().getId()));

        showtime.setAvailableSeats(showtime.getAvailableSeats() + booking.getQuantity());
        showtimeRepository.save(showtime);

        booking.setStatus("CANCELLED");
        Booking savedBooking = bookingRepository.save(booking);

        return BookingResponse.from(savedBooking);
    }
}
