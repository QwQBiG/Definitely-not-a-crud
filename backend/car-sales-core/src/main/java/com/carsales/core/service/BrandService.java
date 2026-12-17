package com.carsales.core.service;

import com.carsales.core.dto.BrandView;
import com.carsales.core.dto.SaveBrandRequest;

import java.util.List;

/** 品牌价格与车型类别管理的业务接口。 */
public interface BrandService {
    /** 返回带类别名称、质保和提成比例的完整品牌视图。 */
    List<BrandView> listBrands();
    /** 按主键查询单个品牌视图。 */
    BrandView getBrand(Long id);
    /** 新增品牌，名称不能重复，类别必须受支持。 */
    BrandView createBrand(SaveBrandRequest request);
    /** 修改品牌当前价格与类别，不影响历史销售记录已保存的成交价快照。 */
    BrandView updateBrand(Long id, SaveBrandRequest request);
    /** 删除没有任何销售记录引用的品牌。 */
    void deleteBrand(Long id);
}
