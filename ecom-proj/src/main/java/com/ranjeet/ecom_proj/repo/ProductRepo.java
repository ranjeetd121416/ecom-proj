package com.ranjeet.ecom_proj.repo;

import com.ranjeet.ecom_proj.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductRepo extends
        JpaRepository<Product,Integer> ,
        JpaSpecificationExecutor<Product> {
}
