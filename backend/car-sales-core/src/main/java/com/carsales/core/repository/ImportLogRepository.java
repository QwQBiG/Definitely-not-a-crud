package com.carsales.core.repository;

import com.carsales.core.model.ImportBatchLog;

/** Excel 导入批次记录的写入接口。 */
public interface ImportLogRepository {
    /** 写入一条导入日志，并把数据库生成的主键写回 log.id。 */
    int insert(ImportBatchLog log);
}
