package com.carsales.core.dto;

import java.util.List;

/** 正式导入后的结果：新增多少条、更新多少条、失败多少条及失败原因。 */
public class ImportResult {
    // 导入的文件名，会同时写入导入日志。
    private String fileName;
    // 文件中读取到的总行数。
    private int totalRows;
    // 按新编号插入的记录数。
    private int insertedRows;
    // 编号已存在而被更新的记录数。
    private int updatedRows;
    // 校验失败或与已有记录冲突而没有写入的行数。
    private int failedRows;
    // 导入日志表生成的主键，用于追溯本次操作。
    private long batchId;
    // 失败行的行号和原因，每项一句。
    private List<String> errors;

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public int getTotalRows() { return totalRows; }
    public void setTotalRows(int totalRows) { this.totalRows = totalRows; }
    public int getInsertedRows() { return insertedRows; }
    public void setInsertedRows(int insertedRows) { this.insertedRows = insertedRows; }
    public int getUpdatedRows() { return updatedRows; }
    public void setUpdatedRows(int updatedRows) { this.updatedRows = updatedRows; }
    public int getFailedRows() { return failedRows; }
    public void setFailedRows(int failedRows) { this.failedRows = failedRows; }
    public long getBatchId() { return batchId; }
    public void setBatchId(long batchId) { this.batchId = batchId; }
    public List<String> getErrors() { return errors; }
    public void setErrors(List<String> errors) { this.errors = errors; }
}
