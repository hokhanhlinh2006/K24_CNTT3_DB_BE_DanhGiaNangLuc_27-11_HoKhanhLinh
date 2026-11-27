package vn.rikkei.cinemabox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class ShowtimeCustomerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    // ==========================================
    // SHOWTIME TESTS
    // ==========================================

    @Test
    @DisplayName("GET /api/showtimes/{id} tồn tại: trả 200 OK với đúng 6 trường")
    void testGetShowtimeById_ThanhCong() throws Exception {
        MvcResult res = mvc.perform(get("/api/showtimes/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.movieTitle").value("Biệt Đội Sấm Sét"))
                .andExpect(jsonPath("$.roomName").value("Phòng IMAX"))
                .andExpect(jsonPath("$.startTime").isNotEmpty())
                .andExpect(jsonPath("$.price").value(120000))
                .andExpect(jsonPath("$.availableSeats").isNumber())
                .andReturn();

        JsonNode node = objectMapper.readTree(res.getResponse().getContentAsString());
        assertThat(node.size()).isEqualTo(6);
    }

    @Test
    @DisplayName("GET /api/showtimes/{id} không tồn tại: trả 404 NOT_FOUND dạng ApiError")
    void testGetShowtimeById_KhongTonTai() throws Exception {
        mvc.perform(get("/api/showtimes/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy suất chiếu id=999999"))
                .andExpect(jsonPath("$.path").value("/api/showtimes/999999"));
    }

    // ==========================================
    // CUSTOMER TESTS
    // ==========================================

    @Test
    @DisplayName("POST /api/customers hợp lệ: trả 201 Created, memberLevel mặc định STANDARD")
    void testCreateCustomer_ThanhCong() throws Exception {
        String payload = """
                {
                  "fullName": "Phan Văn Nam",
                  "email": "nam.phan@example.com",
                  "phone": "0987654321"
                }
                """;

        mvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.fullName").value("Phan Văn Nam"))
                .andExpect(jsonPath("$.email").value("nam.phan@example.com"))
                .andExpect(jsonPath("$.phone").value("0987654321"))
                .andExpect(jsonPath("$.memberLevel").value("STANDARD"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    @DisplayName("POST /api/customers email trùng: trả 409 CONFLICT dạng ApiError")
    void testCreateCustomer_EmailTrung() throws Exception {
        // an.nguyen@example.com đã có sẵn trong data.sql
        String payload = """
                {
                  "fullName": "Nguyễn Văn An Mới",
                  "email": "an.nguyen@example.com",
                  "phone": "0911223344"
                }
                """;

        mvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Email an.nguyen@example.com đã tồn tại trong hệ thống"));
    }

    @Test
    @DisplayName("POST /api/customers dữ liệu sai: thiếu fullName và email sai định dạng trả 400 VALIDATION_FAILED")
    void testCreateCustomer_ValidationFailed() throws Exception {
        String payload = """
                {
                  "fullName": "",
                  "email": "khong-phai-email"
                }
                """;

        mvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details").isArray());
    }

    @Test
    @DisplayName("POST /api/customers memberLevel sai (không phải STANDARD hoặc GOLD): trả 400 VALIDATION_FAILED")
    void testCreateCustomer_MemberLevelSai() throws Exception {
        String payload = """
                {
                  "fullName": "Trần Thị Mai",
                  "email": "mai.tran@example.com",
                  "memberLevel": "DIAMOND"
                }
                """;

        mvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("GET /api/customers/{id} tồn tại: trả 200 OK")
    void testGetCustomerById_ThanhCong() throws Exception {
        mvc.perform(get("/api/customers/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.fullName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.email").value("an.nguyen@example.com"))
                .andExpect(jsonPath("$.memberLevel").value("GOLD"));
    }

    @Test
    @DisplayName("GET /api/customers/{id} không tồn tại: trả 404 NOT_FOUND dạng ApiError")
    void testGetCustomerById_KhongTonTai() throws Exception {
        mvc.perform(get("/api/customers/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    @DisplayName("GET /api/customers danh sách phân trang: trả 200 OK cùng PageResponse")
    void testGetCustomers_PhanTrang() throws Exception {
        mvc.perform(get("/api/customers?page=0&size=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andExpect(jsonPath("$.totalPages").isNumber());
    }

    @Test
    @DisplayName("GET /api/customers page/size không hợp lệ: trả 400 VALIDATION_FAILED")
    void testGetCustomers_PageSizeKhongHopLe() throws Exception {
        // page < 0
        mvc.perform(get("/api/customers?page=-1&size=10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));

        // size < 1
        mvc.perform(get("/api/customers?page=0&size=0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }
}
