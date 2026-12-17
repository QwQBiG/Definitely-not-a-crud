package com.carsales.core.repository;

import com.carsales.core.model.BrandPrice;

import java.util.List;

/** 品牌价格数据访问接口。 */
public interface BrandRepository {
    List<BrandPrice> findAll();
    BrandPrice findById(Long id);
    BrandPrice findByName(String brandName);
    int insert(BrandPrice brand);
    int update(BrandPrice brand);
    int deleteById(Long id);
}

