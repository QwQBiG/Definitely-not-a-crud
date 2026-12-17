package com.carsales.core.repository;

import com.carsales.core.dto.SalesQuery;
import com.carsales.core.model.SalesRecord;

import java.util.List;

/** 销售记录数据访问接口，分页查询和统计所需的查询都在这里声明。 */
public interface SalesRecordRepository {
    List<SalesRecord> search(SalesQuery query);
    long count(SalesQuery query);
    List<SalesRecord> findAll();
    SalesRecord findById(Long id);
    SalesRecord findByRecordNo(String recordNo);
    int insert(SalesRecord record);
    int update(SalesRecord record);
    int deleteById(Long id);
    long countByBrandId(Long brandId);
    long countByBusinessKey(SalesRecord record);
    long findMaxRecordNumber();
}

