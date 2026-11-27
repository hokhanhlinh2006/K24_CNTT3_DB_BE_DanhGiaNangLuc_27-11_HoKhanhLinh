package vn.rikkei.cinemabox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.rikkei.cinemabox.booking.Booking;
import vn.rikkei.cinemabox.booking.BookingRepository;
import vn.rikkei.cinemabox.customer.Customer;
import vn.rikkei.cinemabox.customer.CustomerRepository;
import vn.rikkei.cinemabox.movie.Movie;
import vn.rikkei.cinemabox.movie.MovieRepository;
import vn.rikkei.cinemabox.showtime.Room;
import vn.rikkei.cinemabox.showtime.RoomRepository;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

@SpringBootTest
@AutoConfigureMockMvc
class BookingTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ShowtimeRepository showtimeRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private MovieRepository movieRepository;

    @Autowired
    private RoomRepository roomRepository;

    private Showtime taoSuatChieuMoi(int soGhe, long giaVe) {
        Movie movie = movieRepository.findById(1L).orElseThrow();
        Room room = roomRepository.findById(1L).orElseThrow();
        Showtime st = new Showtime();
        st.setMovie(movie);
        st.setRoom(room);
        st.setStartTime(LocalDateTime.now().plusDays(1));
        st.setPrice(giaVe);
        st.setAvailableSeats(soGhe);
        return showtimeRepository.save(st);
    }

    @Test
    @DisplayName("1. Đặt vé thành công: trừ đúng ghế, status CONFIRMED, có paymentRef")
    void testDatVeThanhCong_TruGheVaCoPaymentRef() throws Exception {
        Showtime st = taoSuatChieuMoi(50, 100000L);
        int gheBanDau = st.getAvailableSeats();

        String payload = """
                {
                  "customerId": 2,
                  "showtimeId": %d,
                  "quantity": 2
                }
                """.formatted(st.getId());

        MvcResult result = mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.customerId").value(2))
                .andExpect(jsonPath("$.showtimeId").value(st.getId()))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(200000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentRef").isNotEmpty())
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(json.get("paymentRef").asText()).startsWith("PAY-");

        Showtime stSau = showtimeRepository.findById(st.getId()).orElseThrow();
        assertThat(stSau.getAvailableSeats()).isEqualTo(gheBanDau - 2);
    }

    @Test
    @DisplayName("2. Khách GOLD: được giảm 10%, làm tròn xuống đúng")
    void testKhachGold_DuocGiam10PhanTram() throws Exception {
        Showtime st = taoSuatChieuMoi(30, 75000L);

        // Khách hàng 1 có memberLevel = GOLD trong data.sql
        Customer customer = customerRepository.findById(1L).orElseThrow();
        assertThat(customer.getMemberLevel()).isEqualTo("GOLD");

        // 3 vé * 75.000 = 225.000đ; giảm 10% còn: 225.000 * 0.9 = 202.500đ
        String payload = """
                {
                  "customerId": 1,
                  "showtimeId": %d,
                  "quantity": 3
                }
                """.formatted(st.getId());

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantity").value(3))
                .andExpect(jsonPath("$.totalAmount").value(202500))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    @DisplayName("3. Quantity không hợp lệ (0 hoặc 11): trả lỗi 400 VALIDATION_FAILED")
    void testQuantityKhongHopLe_TraVe400() throws Exception {
        Showtime st = taoSuatChieuMoi(20, 100000L);

        // quantity = 0
        String payload0 = """
                {
                  "customerId": 2,
                  "showtimeId": %d,
                  "quantity": 0
                }
                """.formatted(st.getId());

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field").value("quantity"));

        // quantity = 11
        String payload11 = """
                {
                  "customerId": 2,
                  "showtimeId": %d,
                  "quantity": 11
                }
                """.formatted(st.getId());

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload11))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field").value("quantity"));

        // customerId null
        String payloadNullCustomer = """
                {
                  "customerId": null,
                  "showtimeId": %d,
                  "quantity": 2
                }
                """.formatted(st.getId());

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadNullCustomer))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("4. Khách hàng không tồn tại: trả 404 NOT_FOUND")
    void testKhachHangKhongTonTai_TraVe404() throws Exception {
        Showtime st = taoSuatChieuMoi(20, 100000L);

        String payload = """
                {
                  "customerId": 999999,
                  "showtimeId": %d,
                  "quantity": 2
                }
                """.formatted(st.getId());

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    @DisplayName("5. Suất chiếu không tồn tại: trả 404 NOT_FOUND")
    void testSuatChieuKhongTonTai_TraVe404() throws Exception {
        String payload = """
                {
                  "customerId": 2,
                  "showtimeId": 999999,
                  "quantity": 2
                }
                """;

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    @DisplayName("6. Không đủ ghế: trả 409 NOT_ENOUGH_SEATS, không tạo booking, không trừ ghế")
    void testKhongDuGhe_TraVe409() throws Exception {
        Showtime st = taoSuatChieuMoi(3, 100000L);
        long tongBookingBanDau = bookingRepository.count();

        String payload = """
                {
                  "customerId": 2,
                  "showtimeId": %d,
                  "quantity": 5
                }
                """.formatted(st.getId());

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("NOT_ENOUGH_SEATS"));

        Showtime stSau = showtimeRepository.findById(st.getId()).orElseThrow();
        assertThat(stSau.getAvailableSeats()).isEqualTo(3);
        assertThat(bookingRepository.count()).isEqualTo(tongBookingBanDau);
    }

    @Test
    @DisplayName("7. Thanh toán thất bại (>1.000.000): trả 402 PAYMENT_FAILED, số ghế giữ nguyên, không sinh booking")
    void testThanhToanThatBai_TraVe402_GheKhongDoiVaKhongCoBooking() throws Exception {
        // Giá 150.000đ, số lượng 8 vé -> Tổng tiền: 1.200.000đ > 1.000.000đ (vượt hạn mức FakePaymentGateway)
        Showtime st = taoSuatChieuMoi(20, 150000L);
        long tongBookingBanDau = bookingRepository.count();

        String payload = """
                {
                  "customerId": 2,
                  "showtimeId": %d,
                  "quantity": 8
                }
                """.formatted(st.getId());

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value(402))
                .andExpect(jsonPath("$.error").value("PAYMENT_FAILED"));

        Showtime stSau = showtimeRepository.findById(st.getId()).orElseThrow();
        assertThat(stSau.getAvailableSeats()).isEqualTo(20);
        assertThat(bookingRepository.count()).isEqualTo(tongBookingBanDau);
    }

    @Test
    @DisplayName("8. Test nhiều request đồng thời: chống bán vượt ghế, không âm ghế, không từ chối nhầm")
    void testNhieuRequestDongThoi_ChongBanVuotGhe() throws Exception {
        int soGheBanDau = 10;
        Showtime st = taoSuatChieuMoi(soGheBanDau, 80000L);

        int soLuongLuong = 20; // 20 luồng đồng thời tranh mua 10 vé
        ExecutorService executor = Executors.newFixedThreadPool(soLuongLuong);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(soLuongLuong);

        AtomicInteger soThanhCong = new AtomicInteger(0);
        AtomicInteger soThatBai = new AtomicInteger(0);
        List<String> paymentRefs = Collections.synchronizedList(new ArrayList<>());

        String payload = """
                {
                  "customerId": 2,
                  "showtimeId": %d,
                  "quantity": 1
                }
                """.formatted(st.getId());

        for (int i = 0; i < soLuongLuong; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await(); // Đợi tất cả luồng sẵn sàng rồi cùng xuất phát
                    MvcResult res = mvc.perform(post("/api/bookings")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(payload))
                            .andReturn();

                    int httpStatus = res.getResponse().getStatus();
                    if (httpStatus == 201) {
                        soThanhCong.incrementAndGet();
                        JsonNode node = objectMapper.readTree(res.getResponse().getContentAsString());
                        paymentRefs.add(node.get("paymentRef").asText());
                    } else if (httpStatus == 409) {
                        soThatBai.incrementAndGet();
                    }
                } catch (Exception e) {
                    // Do nothing
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown(); // Bắn pháo hiệu chạy đồng thời
        doneLatch.await();
        executor.shutdown();

        // Kiểm tra đúng 10 request thành công và 10 request thất bại
        assertThat(soThanhCong.get()).isEqualTo(10);
        assertThat(soThatBai.get()).isEqualTo(10);

        Showtime stSau = showtimeRepository.findById(st.getId()).orElseThrow();
        assertThat(stSau.getAvailableSeats()).isEqualTo(0);

        // Mọi booking CONFIRMED phải có paymentRef và không rỗng
        assertThat(paymentRefs).hasSize(10);
        for (String ref : paymentRefs) {
            assertThat(ref).startsWith("PAY-");
        }

        // Kiểm tra quy tắc bất biến: Số ghế ban đầu = Số ghế còn lại + Tổng vé CONFIRMED
        int tongVeConfirmed = bookingRepository.findAll().stream()
                .filter(b -> b.getShowtime().getId().equals(st.getId()) && "CONFIRMED".equals(b.getStatus()))
                .mapToInt(Booking::getQuantity)
                .sum();
        assertThat(soGheBanDau).isEqualTo(stSau.getAvailableSeats() + tongVeConfirmed);
    }

    @Test
    @DisplayName("Nâng cao: Hủy vé thành công, hoàn lại ghế và chuyển sang CANCELLED")
    void testHuyVeThanhCong_HoanLaiGhe() throws Exception {
        Showtime st = taoSuatChieuMoi(20, 100000L);

        // Đặt 2 vé
        String payload = """
                {
                  "customerId": 2,
                  "showtimeId": %d,
                  "quantity": 2
                }
                """.formatted(st.getId());

        MvcResult res = mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        long bookingId = json.get("id").asLong();

        Showtime stSauDat = showtimeRepository.findById(st.getId()).orElseThrow();
        assertThat(stSauDat.getAvailableSeats()).isEqualTo(18);

        // Gọi hủy vé
        mvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(bookingId))
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        // Số ghế phải được hoàn lại đủ 20
        Showtime stSauHuy = showtimeRepository.findById(st.getId()).orElseThrow();
        assertThat(stSauHuy.getAvailableSeats()).isEqualTo(20);
    }

    @Test
    @DisplayName("Nâng cao: Hủy vé 2 lần trả 409 INVALID_STATE, không hoàn ghế 2 lần")
    void testHuyVeHaiLan_TraVe409InvalidState() throws Exception {
        Showtime st = taoSuatChieuMoi(20, 100000L);

        String payload = """
                {
                  "customerId": 2,
                  "showtimeId": %d,
                  "quantity": 2
                }
                """.formatted(st.getId());

        MvcResult res = mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andReturn();

        long bookingId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();

        // Hủy lần 1: thành công
        mvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isOk());

        // Hủy lần 2: báo lỗi 409 INVALID_STATE
        mvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("INVALID_STATE"));

        // Ghế chỉ được hoàn lại 1 lần thành 20, không thành 22
        Showtime stSauHuy = showtimeRepository.findById(st.getId()).orElseThrow();
        assertThat(stSauHuy.getAvailableSeats()).isEqualTo(20);
    }

    @Test
    @DisplayName("Nâng cao: Hủy vé không tồn tại trả 404 NOT_FOUND")
    void testHuyVeKhongTonTai_TraVe404() throws Exception {
        mvc.perform(post("/api/bookings/999999/cancel"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    @DisplayName("Nâng cao: Test đồng thời có cả thanh toán thành công và thất bại")
    void testDongThoi_CoCaThanhToanThanhCongVaThatBai() throws Exception {
        Showtime st = taoSuatChieuMoi(15, 120000L);

        int soLuongLuong = 10;
        ExecutorService executor = Executors.newFixedThreadPool(soLuongLuong);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(soLuongLuong);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger paymentFailCount = new AtomicInteger(0);
        AtomicInteger seatFailCount = new AtomicInteger(0);

        for (int i = 0; i < soLuongLuong; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    // Nửa số request đặt 9 vé (9 * 120.000 = 1.080.000đ > 1.000.000đ -> thanh toán lỗi 402)
                    // Nửa số request đặt 2 vé (2 * 120.000 = 240.000đ -> thanh toán thành công 201)
                    int qty = (index % 2 == 0) ? 9 : 2;
                    String payload = """
                            {
                              "customerId": 2,
                              "showtimeId": %d,
                              "quantity": %d
                            }
                            """.formatted(st.getId(), qty);

                    MvcResult res = mvc.perform(post("/api/bookings")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(payload))
                            .andReturn();

                    int code = res.getResponse().getStatus();
                    if (code == 201) {
                        successCount.incrementAndGet();
                    } else if (code == 402) {
                        paymentFailCount.incrementAndGet();
                    } else if (code == 409) {
                        seatFailCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    // Do nothing
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        doneLatch.await();
        executor.shutdown();

        // Đảm bảo không request thanh toán thất bại nào làm trừ ghế
        Showtime stSau = showtimeRepository.findById(st.getId()).orElseThrow();
        int tongGheDaDat = bookingRepository.findAll().stream()
                .filter(b -> b.getShowtime().getId().equals(st.getId()) && "CONFIRMED".equals(b.getStatus()))
                .mapToInt(Booking::getQuantity)
                .sum();

        assertThat(15).isEqualTo(stSau.getAvailableSeats() + tongGheDaDat);
        assertThat(stSau.getAvailableSeats()).isGreaterThanOrEqualTo(0);
    }
}
