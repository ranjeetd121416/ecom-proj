
package com.ranjeet.ecom_proj.specification;

import com.ranjeet.ecom_proj.model.Product;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ProductSpecification {

    public static Specification<Product> withFilters(
            String keyword,
            String category) {

        return (root, query, cb) -> {

            List<Predicate> predicates = new ArrayList<>();

            // Search by name OR brand
            if (keyword != null && !keyword.isBlank()) {

                String search = "%"
                        + keyword.trim()
                        .toLowerCase(Locale.ROOT)
                        + "%";

                Predicate nameMatch = cb.like(
                        cb.lower(root.get("name")),
                        search
                );

                Predicate brandMatch = cb.like(
                        cb.lower(root.get("brand")),
                        search
                );

                predicates.add(
                        cb.or(nameMatch, brandMatch)
                );
            }

            // Filter by exact category, ignoring case
            if (category != null && !category.isBlank()) {

                predicates.add(
                        cb.equal(
                                cb.lower(root.get("category")),
                                category.trim()
                                        .toLowerCase(Locale.ROOT)
                        )
                );
            }

            // Combine all active filters using AND
            return cb.and(
                    predicates.toArray(new Predicate[0])
            );
        };
    }
}
