package com.carsales.core.service;

import com.carsales.core.dto.PageResult;
import com.carsales.core.dto.SaveSalesRequest;
import com.carsales.core.dto.SalesQuery;
import com.carsales.core.model.SalesRecord;

import java.util.List;

/** 销售记录增删改查与导出取数的业务接口。 */
public interface SalesService {
    /** 处理多关键字筛选、排序和分页，返回统一分页对象。 */
    PageResult<SalesRecord> searchRecords(SalesQuery query);
    /** 按主键取一条记录，不存在时抛出业务异常。 */
    SalesRecord getRecord(Long id);
    /** 新增记录：取品牌当前价作为快照，计算销售额并检查唯一性。 */
    SalesRecord createRecord(SaveSalesRequest request);
    /** 修改记录：同品牌保留原快照价，更换品牌时采用新品牌当前价。 */
    SalesRecord updateRecord(Long id, SaveSalesRequest request);
    /** 删除指定记录。 */
    void deleteRecord(Long id);
    /** 查询全部记录，供导出 Excel 使用。 */
    List<SalesRecord> listAllRecords();
}
