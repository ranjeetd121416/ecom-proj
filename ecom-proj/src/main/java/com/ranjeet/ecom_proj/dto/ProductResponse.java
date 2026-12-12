
package com.ranjeet.ecom_proj.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.util.Date;

public record ProductResponse(
        Integer id,
        String name,
        String desc,
        String brand,
        BigDecimal price,
        String category,

        @JsonFormat(pattern = "yyyy-MM-dd")
        Date releaseDate,

        boolean available,
        Integer quantity,
        String imageUrl
) {
}
