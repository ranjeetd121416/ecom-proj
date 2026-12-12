
package com.ranjeet.ecom_proj.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.Date;

public record ProductRequest(

        @NotBlank(message = "Product name is required")
        @Size(max = 100,
                message = "Name cannot exceed 100 characters")
        String name,

        @NotBlank(message = "Description is required")
        @Size(max = 255,
                message = "Description cannot exceed 255 characters")
        String desc,

        @NotBlank(message = "Brand is required")
        String brand,

        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.01",
                message = "Price must be greater than zero")
        BigDecimal price,

        @NotBlank(message = "Category is required")
        String category,

        @NotNull(message = "Release date is required")
        @JsonFormat(pattern = "yyyy-MM-dd")
        Date releaseDate,

        @NotNull(message = "Availability is required")
        Boolean available,

        @NotNull(message = "Quantity is required")
        @PositiveOrZero(
                message = "Quantity cannot be negative")
        Integer quantity
) {
}
