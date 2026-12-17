package com.carsales.core.model;

/** 一次 Excel 导入操作的留痕记录，对应 sales_import_log 表。 */
public class ImportBatchLog {
    // 日志主键，插入后由数据库生成。
    private Long id;
    // 上传的文件名。
    private String fileName;
    // 数据总行数。
    private Integer totalRows;
    // 新增记录数。
    private Integer insertedRows;
    // 更新记录数。
    private Integer updatedRows;
    // 失败记录数。
    private Integer failedRows;
    // 执行导入的管理员主键。
    private Long operatorId;
    // 执行导入的管理员显示名称。
    private String operatorName;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public Integer getTotalRows() { return totalRows; }
    public void setTotalRows(Integer totalRows) { this.totalRows = totalRows; }
    public Integer getInsertedRows() { return insertedRows; }
    public void setInsertedRows(Integer insertedRows) { this.insertedRows = insertedRows; }
    public Integer getUpdatedRows() { return updatedRows; }
    public void setUpdatedRows(Integer updatedRows) { this.updatedRows = updatedRows; }
    public Integer getFailedRows() { return failedRows; }
    public void setFailedRows(Integer failedRows) { this.failedRows = failedRows; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public String getOperatorName() { return operatorName; }
    public void setOperatorName(String operatorName) { this.operatorName = operatorName; }
}
