# 以太汽车销售管理系统

**基于 Java 的汽车销售管理系统的设计与实现**

一个以**纯 Java 面向对象业务核心**为基础、同时提供 **Vue 3 Web 端**与 **Console 终端版**的汽车销售管理系统。两个入口共享同一套 Service、MyBatis 持久层和同一个 MySQL 数据库，覆盖登录鉴权、销售记录、品牌价格、统计分析、Excel 导入导出与用户管理。

> 面向对象程序设计课程设计 · Java 17 编译级别 · Spring Boot 3.5.16 · MyBatis · MySQL 8.0 · Redis · Apache POI · Vue 3

---

## ✨ 项目特色

- **面向对象核心突出**：`Vehicle` 抽象父类 + 三个车型子类 + 简单工厂，把继承、方法重写、多态用到实际业务；`SalesRecord`、`BrandPrice` 封装业务状态，Service、Repository、加密器、令牌存储均面向接口编程。
- **同源双入口**：终端版和 Web 版不是两套重复项目。终端通过同一个 jar 的 `--console` 模式启动 Spring 容器（不启动 Tomcat），调用同一套业务与数据库。
- **终端体验完整**：真实终端输入统一使用 `Console`，密码关闭回显并只打印等长星号；ANSI 分页清屏，操作结束按回车返回，支持统计、查询、增删改、品牌、用户、导入导出和 Java 基础演示。
- **数据库约束扎实**：四张 InnoDB 表，包含主键、外键、唯一键、联合业务唯一键、CHECK 约束、查询索引；金额统一 `DECIMAL` 与 `BigDecimal`，销售记录保存成交单价快照。
- **安全不硬编码**：密码使用 BCrypt 加盐密文；登录令牌保存在 Redis 并设置 7200 秒 TTL；数据库、Redis 连接密码只由环境变量注入，源码与文档不含真实凭据。

---

## 🧭 系统功能结构

![系统功能结构图](docs/diagrams/fig2-1-function-tree.png)

围绕“基础数据—业务记录—统计分析—数据交换—系统管理”划分为七个功能模块，Vue 端与终端版共用全部业务能力。

---

## 🏗️ 系统总体架构

![系统总体架构图](docs/diagrams/fig2-4-architecture.png)

- **入口层**：Vue 3 页面负责可视化交互，`ConsoleMenu` 负责键盘交互。
- **适配与装配层**：REST Controller、登录拦截器、`CoreBeanConfig` 依赖注入、统一异常处理、事务导入门面、终端启动入口。
- **纯 Java 业务核心**：业务实现类不依赖 Spring 注解，既能在容器中运行，也能直接测试或由终端调用。
- **基础设施层**：MySQL + MyBatis + HikariCP、Redis 令牌、BCrypt、Apache POI。

---

## 🧩 面向对象核心设计

![面向对象核心类图](docs/diagrams/fig2-2-class-diagram.png)

| 核心成员 | 面向对象知识点 | 实际作用 |
|---|---|---|
| `Vehicle`、`LuxuryVehicle`、`FamilyVehicle`、`EconomyVehicle` | 抽象类、继承、`super`、`@Override`、多态 | 豪华型质保 5 年/提成 2%，家用型 4 年/1.5%，经济型 3 年/1%；父类模板方法调用子类重写规则 |
| `VehicleFactory` | 简单工厂、多态返回 | 按 `LUXURY / FAMILY / ECONOMY` 创建对应子类对象，非法类别抛业务异常 |
| `SalesRecord`、`BrandPrice`、`UserAccount` | 封装、信息隐藏 | `private` 字段 + getter/setter；金额用 `BigDecimal`；记录成交单价快照 |
| `SalesService`、`BrandService`、`AuthService` 等 | 接口、依赖倒置、单一职责 | 业务规则集中在纯 Java 实现类，网页与终端只依赖接口 |
| `PasswordEncryptor`、`TokenStore` | 网关接口、可替换实现 | 核心不依赖 BCrypt/Redis 具体库 |
| `BusinessException`、`UserRole` | 自定义异常、枚举、泛型、集合 | 统一中文错误原因；角色限定 ADMIN/SALES；`PageResult<T>`、`List`、`Map`、`Comparator` 用于查询与统计 |

---

## 🗄️ 数据库设计

![数据库 E-R 图](docs/diagrams/fig2-3-er-diagram.png)

数据库 `car_sales` 使用 MySQL 8.0、InnoDB、utf8mb4，共四张表：

| 表 | 作用 | 关键设计 |
|---|---|---|
| `sys_user` | 系统用户与角色 | `username` 唯一；`password_hash` 仅存 BCrypt 密文；`role` 仅允许 `ADMIN / SALES` |
| `brand_price` | 品牌当前指导价与车型类别 | `brand_name` 唯一；价格与类别 CHECK 约束 |
| `sales_record` | 地区—季度—品牌汇总销售记录 | `record_no` 唯一；`(region, quarter, brand_id)` 联合唯一；`brand_id` 外键；`unit_price` 快照、`sales_amount` 由业务层计算 |
| `sales_import_log` | Excel 导入批次日志 | 记录文件、总行数、新增/更新/失败数量、操作人与时间，便于追溯 |

- `sales_record.brand_id → brand_price.id`：一个品牌可对应多条销售记录，`ON DELETE RESTRICT` 防止误删被引用品牌。
- `sales_import_log.operator_id → sys_user.id`：一个用户可以产生多条导入日志，操作人字段允许为空以保留历史记录。

---

## 💻 同源终端版

同一个可执行 jar 增加 `--console` 参数即可进入终端模式，不占用 Web 端口：

```text
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 \
  -jar backend/car-sales-boot/target/car-sales-boot.jar --console
```

Windows 可直接运行根目录的 `run-console.cmd`，但需先设置环境变量 `DB_PASSWORD`、`REDIS_PASSWORD`，格式为 `KEY=VALUE` 形式的环境变量，不写入源码。

```text
──────────── 主菜单（未登录）────────────
  1. 登录系统（管理员 / 销售员）
  2. Java 基础演示（不连接数据库，可直接运行）
  0. 退出程序
```

登录后的业务菜单：

| 菜单 | 功能 | 权限 |
|---|---|---|
| 1 | 查看统计概览：记录数、总销量、总销售额、预计提成、品牌/地区/季度汇总 | 已登录 |
| 2 | 多条件查询销售记录：地区、品牌、季度、销量区间、排序、分页 | 已登录 |
| 3 / 4 | 新增 / 修改销售记录：自动取当前价快照、重算金额、唯一性校验 | 已登录 |
| 5 | 删除销售记录（显示详情并二次确认） | 仅管理员 |
| 6 | 查看品牌价格；新增、修改、删除品牌 | 维护仅管理员 |
| 7 | 从指定路径导入 `.xlsx`：先预览校验，再确认幂等写入 | 仅管理员 |
| 8 | 导出全部销售记录到指定 `.xlsx` 路径 | 已登录 |
| 9 | 用户管理：新增、角色、启停、重置密码、删除 | 仅管理员 |
| 10 | Java 基础演示：继承多态、BigDecimal 金额、for+Map 统计、BusinessException 校验 | 无需登录 |

**终端交互细节**

- 密码输入无回显，回车后只显示等长 `*`；真实密码只交给 BCrypt 校验，不写入日志或文件。
- 每个菜单页自动清屏，业务操作后提示“按回车返回主菜单……”，长输出不再堆在窗口底部。
- 首次登录时才触发 HikariCP 连接 MySQL；启动日志中的 `HikariPool-1 Starting / Start completed` 属于正常的延迟初始化。
- 终端路径提示统一使用正斜杠 `/`（Windows 同样接受，例如 `D:/data/sales.xlsx`），导出后导入可直接回车采用默认 `exports/sales-records.xlsx`；Excel 导入既支持附件原始双表模板，也支持回导本系统导出的“销售记录”工作簿（按编号幂等更新）。

---

## 🛠️ 技术栈

| 层次 | 技术 |
|---|---|
| 语言与构建 | Java（release 17）、Maven 多模块 |
| 核心框架 | Spring Boot 3.5.16、MyBatis Spring Boot Starter 3.0.5 |
| 数据库与缓存 | MySQL 8.0、HikariCP、Redis、Spring Data Redis（`StringRedisTemplate`） |
| 安全 | BCrypt 密码密文、UUID 登录令牌、登录拦截器、`@RequireRole` 角色注解 |
| Excel | Apache POI 5.5.1，自定义读取器与格式化写出器 |
| Web 前端 | Vue 3、Vite、Element Plus、Pinia、Vue Router、Axios、ECharts |
| 部署 | Spring Boot 可执行 jar、Nginx 子路径托管与反向代理、HTTPS |

---

## 📁 工程结构

```text
.
├── backend/
│   ├── car-sales-core/          # 纯 Java 核心：Vehicle 家族、实体、Service 接口与实现、Repository 接口、异常
│   ├── car-sales-excel/         # Apache POI：工作簿读取器、写出器
│   ├── car-sales-boot/          # Spring Boot 外壳：启动类、REST、ConsoleMenu、安全、MyBatis XML、application.yml
│   └── pom.xml                  # Maven 多模块聚合
├── database/
│   ├── 01_schema.sql            # 四张表结构、约束与索引
│   └── 02_seed.sql              # 初始品牌与销售数据（账号密码只存 BCrypt 密文）
├── frontend/                    # Vue 3 + Element Plus + ECharts 图形界面
├── docs/diagrams/               # README 使用的四张架构/设计图
├── run-console.cmd              # Windows 终端版启动脚本（ASCII-only，需先设置环境变量）
├── LICENSE                      # Apache-2.0
└── README.md
```

---

## 🚀 本地运行概要

### 1. 准备基础服务

- MySQL 8.0：执行 `database/01_schema.sql` 与 `database/02_seed.sql`，创建 `car_sales` 数据库及初始数据。
- Redis：用于保存登录令牌；默认连接 `127.0.0.1:6380`，可用 `REDIS_HOST / REDIS_PORT` 覆盖。
- 首次登录后请立即在“用户管理”或数据库中把初始账号改为高强度密码。

### 2. 构建后端

```text
cd backend
mvn clean package
```

构建产物：`backend/car-sales-boot/target/car-sales-boot.jar`。

### 3. 设置环境变量（不要提交真实密码）

```text
DB_URL=jdbc:mysql://127.0.0.1:3306/car_sales?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
DB_USERNAME=car_sales
DB_PASSWORD=你的数据库密码
REDIS_HOST=127.0.0.1
REDIS_PORT=6380
REDIS_PASSWORD=你的Redis密码
```

### 4. 启动入口

```text
# Web 后端（默认端口 8080，可用 SERVER_PORT 覆盖）
java -jar backend/car-sales-boot/target/car-sales-boot.jar

# 终端版（不启动 Tomcat）
run-console.cmd
```

前端开发：

```text
cd frontend
npm install
npm run dev
```

默认接口基址与前端构建的环境变量见 `frontend/src/api/http.js` 与 Vite 配置；生产环境由 Nginx 把静态页面和 `/api` 反向代理到同一个域名下。

---

## ✅ 核心功能清单

| 模块 | Web 端 | 终端版 |
|---|---|---|
| 登录、退出、BCrypt 校验、角色令牌 | ✔ | ✔（密码掩码） |
| 驾驶舱 KPI、品牌/地区/季度图表 | ✔ | ✔（等宽表格） |
| 销售记录动态查询、排序、分页 | ✔ | ✔ |
| 新增、修改销售记录（价格快照） | ✔ | ✔ |
| 删除销售记录（仅管理员） | ✔ | ✔ |
| 品牌价格查看、维护 | ✔ | ✔ |
| Excel 上传预览与事务导入、幂等更新 | ✔ | ✔（本地路径、预览后确认） |
| Excel 导出标准工作簿 | ✔ 浏览器下载 | ✔ 指定保存路径 |
| 用户管理、启停、重置密码 | ✔ | ✔ |
| Java 基础运行演示 | — | ✔ |

---

## 📌 说明

- 本项目用于面向对象程序设计课程设计学习与展示。
- 在线演示与本地开发数据库彼此独立；请勿在公开页面、截图、Issue 或提交中暴露真实密码、令牌、数据库连接串。
- 许可证：[Apache License 2.0](LICENSE)。
