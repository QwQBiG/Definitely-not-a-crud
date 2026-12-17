package com.carsales.core.service;

import com.carsales.core.dto.PageResult;
import com.carsales.core.dto.SaveSalesRequest;
import com.carsales.core.dto.SalesQuery;
import com.carsales.core.model.SalesRecord;

import java.util.List;

/** 销售记录增删改查与导出取数的业务接口。 */
public interface SalesService {
    PageResult<SalesRecord> searchRecords(SalesQuery query);
    SalesRecord getRecord(Long id);
    SalesRecord createRecord(SaveSalesRequest request);
    SalesRecord updateRecord(Long id, SaveSalesRequest request);
    void deleteRecord(Long id);
    List<SalesRecord> listAllRecords();
}

