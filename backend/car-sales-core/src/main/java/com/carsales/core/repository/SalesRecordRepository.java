package com.carsales.core.repository;

import com.carsales.core.dto.SalesQuery;
import com.carsales.core.model.SalesRecord;

import java.util.List;

/** 销售记录数据访问接口，分页查询和统计所需的查询都在这里声明。 */
public interface SalesRecordRepository {
    /** 按多关键字、排序和分页条件查询当前页销售记录。 */
    List<SalesRecord> search(SalesQuery query);
    /** 统计满足相同筛选条件的总条数，用于计算总页数。 */
    long count(SalesQuery query);
    /** 查询全部销售记录，供纯 Java 统计和导出使用。 */
    List<SalesRecord> findAll();
    /** 按主键查询单条销售记录，并关联出品牌名称和类别。 */
    SalesRecord findById(Long id);
    /** 按业务编号查询单条销售记录，用于编号唯一性校验和导入更新。 */
    SalesRecord findByRecordNo(String recordNo);
    /** 插入记录并把数据库生成的主键写回 record.id。 */
    int insert(SalesRecord record);
    /** 更新已有的销售量、单价快照、销售额等字段。 */
    int update(SalesRecord record);
    /** 按主键删除销售记录。 */
    int deleteById(Long id);
    /** 统计某品牌被多少条销售记录引用，删除品牌前检查。 */
    long countByBrandId(Long brandId);
    /** 统计同地区、同季度、同品牌组合的记录数；更新时排除自己的 id。 */
    long countByBusinessKey(SalesRecord record);
    /** 找出纯数字编号中的最大数字，没有记录时返回 0。 */
    long findMaxRecordNumber();
}
