package vn.rikkei.cinemabox.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record CustomerRequest(
        @NotBlank(message = "fullName không được để trống")
        String fullName,

        @NotBlank(message = "email không được để trống")
        @Email(message = "email không đúng định dạng")
        String email,

        String phone,

        String memberLevel
) {
}
