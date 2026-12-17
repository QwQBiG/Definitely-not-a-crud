package com.carsales.core.repository;

import com.carsales.core.model.ImportBatchLog;

/** Excel 导入批次记录的写入接口。 */
public interface ImportLogRepository {
    int insert(ImportBatchLog log);
}
