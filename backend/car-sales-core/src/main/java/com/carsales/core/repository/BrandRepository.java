package com.carsales.core.repository;

import com.carsales.core.model.BrandPrice;

import java.util.List;

/** 品牌价格数据访问接口。 */
public interface BrandRepository {
    /** 查询所有品牌，按编号升序；统计和下拉框都使用它。 */
    List<BrandPrice> findAll();
    /** 按主键查询品牌，修改、删除和销售记录取价时使用。 */
    BrandPrice findById(Long id);
    /** 按名称精确查询，用于重名校验和导入时按品牌名匹配主键。 */
    BrandPrice findByName(String brandName);
    /** 新增品牌，数据库生成的主键写回 brand.id。 */
    int insert(BrandPrice brand);
    /** 更新品牌的名称、当前指导价和车型类别。 */
    int update(BrandPrice brand);
    /** 按主键删除没有被销售记录引用的品牌。 */
    int deleteById(Long id);
}
