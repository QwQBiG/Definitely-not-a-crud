package com.carsales.core.model;

/** 一次 Excel 导入操作的留痕记录，对应 sales_import_log 表。 */
public class ImportBatchLog {
    private Long id;
    private String fileName;
    private Integer totalRows;
    private Integer insertedRows;
    private Integer updatedRows;
    private Integer failedRows;
    private Long operatorId;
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
