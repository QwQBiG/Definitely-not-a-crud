package com.carsales.core.service;

import com.carsales.core.dto.BrandView;
import com.carsales.core.dto.SaveBrandRequest;

import java.util.List;

/** 品牌价格与车型类别管理的业务接口。 */
public interface BrandService {
    List<BrandView> listBrands();
    BrandView getBrand(Long id);
    BrandView createBrand(SaveBrandRequest request);
    BrandView updateBrand(Long id, SaveBrandRequest request);
    void deleteBrand(Long id);
}

