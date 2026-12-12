
package com.ranjeet.ecom_proj.controller;

import com.ranjeet.ecom_proj.dto.ProductRequest;
import com.ranjeet.ecom_proj.dto.ProductResponse;
import com.ranjeet.ecom_proj.exception.ResourceNotFoundException;
import com.ranjeet.ecom_proj.mapper.ProductMapper;
import com.ranjeet.ecom_proj.model.Product;
import com.ranjeet.ecom_proj.response.ApiResponse;
import com.ranjeet.ecom_proj.response.PageResponse;
import com.ranjeet.ecom_proj.service.ProductService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.util.List;

@RestController
@CrossOrigin(origins = "http://localhost:5173")
@RequestMapping("/api")
public class ProductController {

    private final ProductService service;
    private final ProductMapper mapper;

    public ProductController(
            ProductService service,
            ProductMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    // GET ALL PRODUCTS
    @GetMapping("/products")
    public ResponseEntity<ApiResponse<List<ProductResponse>>>
    getAllProducts() {

        List<ProductResponse> products =
                service.getAllProducts()
                        .stream()
                        .map(mapper::toResponse)
                        .toList();

        return ResponseEntity.ok(
                ApiResponse.of(
                        HttpStatus.OK,
                        "Products fetched successfully",
                        products
                )
        );
    }


    @GetMapping("/products/search")
    public ResponseEntity<ApiResponse<PageResponse<ProductResponse>>>
    searchProducts(

            @RequestParam(defaultValue = "")
            String keyword,

            @RequestParam(defaultValue = "")
            String category,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "10")
            int size,

            @RequestParam(defaultValue = "id")
            String sortBy,

            @RequestParam(defaultValue = "asc")
            String direction
    ) {

        Page<ProductResponse> result = service.searchProducts(
                        keyword,
                        category,
                        page,
                        size,
                        sortBy,
                        direction
                )
                .map(mapper::toResponse);

        PageResponse<ProductResponse> pageResponse =
                PageResponse.from(result);

        return ResponseEntity.ok(
                ApiResponse.of(
                        HttpStatus.OK,
                        "Products retrieved successfully",
                        pageResponse
                )
        );
    }


    // GET PRODUCT BY ID
    @GetMapping("/product/{id}")
    public ResponseEntity<ApiResponse<ProductResponse>>
    getProduct(@PathVariable int id) {

        Product product = service.getProductsById(id);

        return ResponseEntity.ok(
                ApiResponse.of(
                        HttpStatus.OK,
                        "Product fetched successfully",
                        mapper.toResponse(product)
                )
        );
    }

    // CREATE PRODUCT
    @PostMapping("/product")
    public ResponseEntity<ApiResponse<ProductResponse>>
    addProduct(
            @Valid @RequestPart("product")
            ProductRequest request,

            @RequestPart(
                    value = "imageFile",
                    required = false)
            MultipartFile imageFile)
            throws IOException {

        Product product = mapper.toEntity(request);

        Product savedProduct =
                service.addProduct(product, imageFile);

        ProductResponse response =
                mapper.toResponse(savedProduct);

        URI location = URI.create(
                "/api/product/" + savedProduct.getId());

        return ResponseEntity.created(location)
                .body(ApiResponse.of(
                        HttpStatus.CREATED,
                        "Product created successfully",
                        response
                ));
    }

    // GET PRODUCT IMAGE
    @GetMapping("/product/{productId}/image")
    public ResponseEntity<byte[]> getImageByProductId(
            @PathVariable int productId) {

        Product product =
                service.getProductsById(productId);

        if (product.getImageData() == null
                || product.getImageData().length == 0
                || product.getImageType() == null) {

            throw new ResourceNotFoundException(
                    "Image not found for product id: "
                            + productId);
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(
                        product.getImageType()))
                .body(product.getImageData());
    }

    // UPDATE PRODUCT
    @PutMapping("/product/{id}")
    public ResponseEntity<ApiResponse<ProductResponse>>
    updateProduct(
            @PathVariable int id,

            @Valid @RequestPart("product")
            ProductRequest request,

            @RequestPart(
                    value = "imageFile",
                    required = false)
            MultipartFile imageFile)
            throws IOException {

        Product product = mapper.toEntity(request);

        Product updatedProduct = service.updateProduct(
                id, product, imageFile);

        return ResponseEntity.ok(
                ApiResponse.of(
                        HttpStatus.OK,
                        "Product updated successfully",
                        mapper.toResponse(updatedProduct)
                )
        );
    }

    // DELETE PRODUCT
    @DeleteMapping("/product/{id}")
    public ResponseEntity<Void> deleteProduct(
            @PathVariable int id) {

        service.deleteProduct(id);

        return ResponseEntity.noContent().build();
    }
}
