
package com.ranjeet.ecom_proj.mapper;

import com.ranjeet.ecom_proj.dto.ProductRequest;
import com.ranjeet.ecom_proj.dto.ProductResponse;
import com.ranjeet.ecom_proj.model.Product;
import org.springframework.stereotype.Component;

@Component
public class ProductMapper {

    public Product toEntity(ProductRequest request) {

        Product product = new Product();

        updateEntity(request, product);

        return product;
    }

    public void updateEntity(
            ProductRequest request,
            Product product) {

        product.setName(request.name());
        product.setDesc(request.desc());
        product.setBrand(request.brand());
        product.setPrice(request.price());
        product.setCategory(request.category());
        product.setReleaseDate(request.releaseDate());
        product.setAvailable(request.available());
        product.setQuantity(request.quantity());
    }

    public ProductResponse toResponse(Product product) {

        String imageUrl = null;

        if (product.getImageData() != null
                && product.getImageData().length > 0) {

            imageUrl = "/api/product/"
                    + product.getId() + "/image";
        }

        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDesc(),
                product.getBrand(),
                product.getPrice(),
                product.getCategory(),
                product.getReleaseDate(),
                product.isAvailable(),
                product.getQuantity(),
                imageUrl
        );
    }
}
