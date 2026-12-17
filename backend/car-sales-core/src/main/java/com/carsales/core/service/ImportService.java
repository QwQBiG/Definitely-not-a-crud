package com.carsales.core.service;

import com.carsales.core.dto.ImportPreview;
import com.carsales.core.dto.ImportResult;
import com.carsales.core.dto.ImportRow;

import java.util.List;

/** Excel 销售数据预览校验与正式入库的业务接口。 */
public interface ImportService {
    /** 只校验并返回预览，不向数据库写任何销售记录或日志。 */
    ImportPreview preview(String fileName, List<ImportRow> parsedRows);
    /** 正式导入：有效行按编号新增或更新，并记录操作日志。 */
    ImportResult importRows(String fileName, List<ImportRow> parsedRows, Long operatorId, String operatorName);
}
