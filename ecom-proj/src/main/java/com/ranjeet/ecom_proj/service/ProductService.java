
package com.ranjeet.ecom_proj.service;

import com.ranjeet.ecom_proj.exception.ResourceNotFoundException;
import com.ranjeet.ecom_proj.model.Product;
import com.ranjeet.ecom_proj.repo.ProductRepo;

import com.ranjeet.ecom_proj.specification.ProductSpecification;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

import java.util.Locale;
import java.util.Set;

@Service
public class ProductService {

    @Autowired
    private ProductRepo repo;

    public List<Product> getAllProducts() {
        return repo.findAll();
    }


    public Page<Product> searchProducts(
            String keyword,
            String category,
            int page,
            int size,
            String sortBy,
            String direction) {

        // 1. Validate pagination
        if (page < 0) {
            throw new IllegalArgumentException(
                    "Page number cannot be negative");
        }

        if (size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page size must be between 1 and 100");
        }

        // 2. Allow only known entity fields for sorting
        Set<String> allowedFields = Set.of(
                "id",
                "name",
                "brand",
                "category",
                "price",
                "quantity",
                "releaseDate"
        );

        if (!allowedFields.contains(sortBy)) {
            throw new IllegalArgumentException(
                    "Invalid sort field: " + sortBy);
        }

        // 3. Validate sort direction
        Sort.Direction sortDirection;

        if ("asc".equalsIgnoreCase(direction)) {
            sortDirection = Sort.Direction.ASC;
        } else if ("desc".equalsIgnoreCase(direction)) {
            sortDirection = Sort.Direction.DESC;
        } else {
            throw new IllegalArgumentException(
                    "Direction must be asc or desc");
        }

        // 4. Create sorting rules
        Sort sort = Sort.by(sortDirection, sortBy);

        // Add a stable tie-breaker to sorting
        if (!sortBy.equals("id")) {
            sort = sort.and(Sort.by("id").ascending());
        }

        // 5. Create pagination configuration
        Pageable pageable = PageRequest.of(
                page,
                size,
                sort
        );

        // 6. Build the search/filter conditions
        Specification<Product> specification =
                ProductSpecification.withFilters(
                        keyword,
                        category
                );

        // 7. Execute query in MySQL
        return repo.findAll(specification, pageable);
    }


    public Product getProductsById(int id) {
        return repo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Product not found with id: " + id));
    }

    public Product addProduct(
            Product product,
            MultipartFile imageFile) throws IOException {

        if (imageFile == null || imageFile.isEmpty()) {
            throw new IllegalArgumentException(
                    "Product image is required");
        }

        product.setImageName(
                imageFile.getOriginalFilename());
        product.setImageType(
                imageFile.getContentType());
        product.setImageData(
                imageFile.getBytes());

        return repo.save(product);
    }

    public Product updateProduct(
            int id,
            Product product,
            MultipartFile imageFile) throws IOException {

        Product existingProduct = repo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Product not found with id: " + id));

        existingProduct.setName(product.getName());
        existingProduct.setDesc(product.getDesc());
        existingProduct.setBrand(product.getBrand());
        existingProduct.setPrice(product.getPrice());
        existingProduct.setCategory(product.getCategory());
        existingProduct.setReleaseDate(product.getReleaseDate());
        existingProduct.setAvailable(product.isAvailable());
        existingProduct.setQuantity(product.getQuantity());

        if (imageFile != null && !imageFile.isEmpty()) {
            existingProduct.setImageName(
                    imageFile.getOriginalFilename());
            existingProduct.setImageType(
                    imageFile.getContentType());
            existingProduct.setImageData(
                    imageFile.getBytes());
        }

        return repo.save(existingProduct);
    }

    public void deleteProduct(int id) {

        Product existingProduct = repo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Product not found with id: " + id));

        repo.delete(existingProduct);
    }
}
