package com.carsales.core.service;

import com.carsales.core.dto.ImportPreview;
import com.carsales.core.dto.ImportResult;
import com.carsales.core.dto.ImportRow;

import java.util.List;

/** Excel 销售数据预览校验与正式入库的业务接口。 */
public interface ImportService {
    ImportPreview preview(String fileName, List<ImportRow> parsedRows);
    ImportResult importRows(String fileName, List<ImportRow> parsedRows, Long operatorId, String operatorName);
}
