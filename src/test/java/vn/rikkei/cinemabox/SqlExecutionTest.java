package vn.rikkei.cinemabox;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class SqlExecutionTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String docCauLenhSql(String duongDan) throws Exception {
        List<String> lines = Files.readAllLines(Path.of(duongDan));
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.startsWith("--") && !trimmed.isEmpty()) {
                sb.append(line).append(" ");
            }
        }
        return sb.toString().trim();
    }

    @Test
    @DisplayName("Test SQL F1: Thực thi CREATE TABLE reviews và kiểm tra ràng buộc")
    void testSqlF1_Reviews() throws Exception {
        String sql = docCauLenhSql("sql/fresher/f1_reviews.sql");
        // Chạy lệnh tạo bảng reviews
        jdbcTemplate.execute("DROP TABLE IF EXISTS reviews CASCADE;");
        jdbcTemplate.execute(sql);

        // Chèn thử dữ liệu hợp lệ
        jdbcTemplate.update("INSERT INTO reviews (customer_id, movie_id, rating, content) VALUES (1, 1, 5, 'Phim rất hay')");

        List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT * FROM reviews WHERE customer_id = 1");
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).get("rating")).isEqualTo(5);
    }

    @Test
    @DisplayName("Test SQL I1: Phim thể loại ACTION")
    void testSqlI1_PhimHanhDong() throws Exception {
        String sql = docCauLenhSql("sql/intern/i1_phim_hanh_dong.sql");
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);

        assertThat(rows).isNotEmpty();
        for (Map<String, Object> row : rows) {
            assertThat(row.get("genre")).isEqualTo("ACTION");
        }
    }

    @Test
    @DisplayName("Test SQL I2: Suất chiếu ngày 05/12/2026 còn từ 20 ghế")
    void testSqlI2_SuatChieu0512() throws Exception {
        String sql = docCauLenhSql("sql/intern/i2_suat_chieu_05_12.sql");
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);

        assertThat(rows).isNotEmpty();
        for (Map<String, Object> row : rows) {
            int seats = ((Number) row.get("available_seats")).intValue();
            assertThat(seats).isGreaterThanOrEqualTo(20);
            String startTime = row.get("start_time").toString();
            assertThat(startTime).contains("2026-12-05");
        }
    }

    @Test
    @DisplayName("Test SQL I3: Vé đã xác nhận của khách an.nguyen@example.com")
    void testSqlI3_VeCuaKhach() throws Exception {
        String sql = docCauLenhSql("sql/intern/i3_ve_cua_khach.sql");
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);

        assertThat(rows).isNotEmpty();
        for (Map<String, Object> row : rows) {
            assertThat(row.get("status")).isEqualTo("CONFIRMED");
            assertThat(((Number) row.get("customer_id")).longValue()).isEqualTo(1L);
        }
    }

    @Test
    @DisplayName("Test SQL F2: Doanh thu theo phim (giữ cả phim chưa có vé)")
    void testSqlF2_DoanhThuTheoPhim() throws Exception {
        String sql = docCauLenhSql("sql/fresher/f2_doanh_thu_theo_phim.sql");
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);

        // Có 10 phim trong data.sql
        assertThat(rows).hasSize(10);
        for (Map<String, Object> row : rows) {
            assertThat(row).containsKey("title");
            assertThat(row).containsKey("total_revenue");
            assertThat(((Number) row.get("total_revenue")).longValue()).isGreaterThanOrEqualTo(0L);
        }
    }

    @Test
    @DisplayName("Test SQL F3: Khách hàng chi tiêu cao")
    void testSqlF3_KhachChiTieuCao() throws Exception {
        String sql = docCauLenhSql("sql/fresher/f3_khach_chi_tieu_cao.sql");
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);

        assertThat(rows).isNotEmpty();
        for (Map<String, Object> row : rows) {
            long spent = ((Number) row.get("total_spent")).longValue();
            assertThat(spent).isGreaterThanOrEqualTo(500000L);
        }
    }
}
