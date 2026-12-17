-- 汽车销售管理系统 数据库结构（MySQL 8.0）
-- 首次使用或需要重置演示数据时，用管理员账号执行本文件，再执行 02_seed.sql。

CREATE DATABASE IF NOT EXISTS car_sales
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

USE car_sales;

-- 先删有外键引用的子表，再删父表，保证脚本可以重复执行。
DROP TABLE IF EXISTS sales_import_log;
DROP TABLE IF EXISTS sales_record;
DROP TABLE IF EXISTS brand_price;
DROP TABLE IF EXISTS sys_user;

-- 系统用户表：密码只存 BCrypt 密文；role 只有 ADMIN、SALES 两种。
CREATE TABLE sys_user (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  username VARCHAR(50) NOT NULL COMMENT '登录名',
  password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码密文',
  display_name VARCHAR(50) NOT NULL COMMENT '显示名称',
  role VARCHAR(20) NOT NULL COMMENT '角色：ADMIN 管理员，SALES 销售员',
  enabled TINYINT(1) NOT NULL DEFAULT 1 COMMENT '1 启用，0 停用',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_sys_user_username (username),
  CONSTRAINT chk_sys_user_role CHECK (role IN ('ADMIN', 'SALES'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统用户';

-- 品牌价格表：保存品牌当前指导价及车型类别，类别决定对应的 Vehicle 子类。
CREATE TABLE brand_price (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  brand_name VARCHAR(50) NOT NULL COMMENT '品牌名称',
  unit_price DECIMAL(12,2) NOT NULL COMMENT '当前销售单价（元）',
  category_code VARCHAR(20) NOT NULL COMMENT '车型类别：LUXURY 豪华型，FAMILY 家用型，ECONOMY 经济型',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_brand_price_name (brand_name),
  CONSTRAINT chk_brand_price_positive CHECK (unit_price > 0),
  CONSTRAINT chk_brand_category CHECK (category_code IN ('LUXURY', 'FAMILY', 'ECONOMY'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='品牌当前价格与车型类别';

-- 销售记录表：每条记录是地区、季度、品牌三个维度的一份汇总销量。
-- unit_price 保存成交时的单价快照，sales_amount 保存业务层计算的销售额。
CREATE TABLE sales_record (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  record_no VARCHAR(20) NOT NULL COMMENT '业务记录编号',
  region VARCHAR(30) NOT NULL COMMENT '销售地区',
  quarter TINYINT NOT NULL COMMENT '季度 1～4',
  brand_id BIGINT NOT NULL COMMENT '品牌主键',
  sales_quantity INT NOT NULL COMMENT '销售量（辆）',
  unit_price DECIMAL(12,2) NOT NULL COMMENT '成交单价快照（元）',
  sales_amount DECIMAL(18,2) NOT NULL COMMENT '销售额（元）',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_sales_record_no (record_no),
  UNIQUE KEY uk_sales_business_key (region, quarter, brand_id),
  KEY idx_sales_brand (brand_id),
  KEY idx_sales_amount (sales_amount),
  CONSTRAINT fk_sales_brand FOREIGN KEY (brand_id) REFERENCES brand_price (id) ON DELETE RESTRICT,
  CONSTRAINT chk_sales_quarter CHECK (quarter BETWEEN 1 AND 4),
  CONSTRAINT chk_sales_quantity CHECK (sales_quantity > 0),
  CONSTRAINT chk_sales_unit_price CHECK (unit_price > 0),
  CONSTRAINT chk_sales_amount CHECK (sales_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='地区季度品牌汇总销售记录';

-- 导入日志表：每次正式导入留一条记录，方便追溯谁在什么时候导入了什么文件。
CREATE TABLE sales_import_log (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  file_name VARCHAR(255) NOT NULL COMMENT '上传文件名',
  total_rows INT NOT NULL COMMENT '文件中的数据总行数',
  inserted_rows INT NOT NULL COMMENT '新增行数',
  updated_rows INT NOT NULL COMMENT '更新行数',
  failed_rows INT NOT NULL COMMENT '失败行数',
  operator_id BIGINT NULL COMMENT '操作人主键',
  operator_name VARCHAR(50) NOT NULL COMMENT '操作人显示名称',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '导入时间',
  PRIMARY KEY (id),
  KEY idx_import_operator (operator_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Excel 导入批次日志';
