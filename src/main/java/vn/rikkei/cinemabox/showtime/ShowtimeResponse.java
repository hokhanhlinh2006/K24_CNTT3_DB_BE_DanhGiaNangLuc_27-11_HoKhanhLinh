package vn.rikkei.cinemabox.showtime;

import java.time.LocalDateTime;

/**
 * DTO trả về thông tin suất chiếu gồm đúng 6 trường theo yêu cầu đề bài.
 */
public record ShowtimeResponse(
        Long id,
        String movieTitle,
        String roomName,
        LocalDateTime startTime,
        Long price,
        Integer availableSeats
) {
    public static ShowtimeResponse from(Showtime s) {
        return new ShowtimeResponse(
                s.getId(),
                s.getMovie().getTitle(),
                s.getRoom().getName(),
                s.getStartTime(),
                s.getPrice(),
                s.getAvailableSeats()
        );
    }
}
