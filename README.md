# 广州中考公办高中录取模拟系统

软件系统开发实践课程设计（3 人组）。按任务书简化规则，模拟广州中考公办高中四个批次的投档录取：自主招生 → 名额分配 → 第三批统招 → 第四批统招。

**核心评价点**：录取规则正确性（35%）＋ 测试与验证（25%）。界面和框架是次要的，规则实现和测试证据是主要工作。

## 技术栈

- 后端：Java 21 + Spring Boot 3 + Maven（投档引擎做成纯 Java 模块，不依赖框架，便于 JUnit 单测）
- 数据库：MySQL 8（utf8mb4）
- 前端：Vue3 + Element Plus（后续搭建）
- 测试：JUnit 5
- 协作：Git + GitHub（远程仓库名建议 `gz-zk-admission-simulator`）

## 目录结构

```
中考录取模拟系统/
├── README.md                  # 本文件：项目说明 + 协作约定
├── docs/                      # 设计文档（全组共享，改前先通知）
│   ├── 01-规则清单.md          # 录取规则判定表 + 投档伪代码（引擎与测试的共同依据）
│   ├── 02-数据库设计.md        # ER 图 + 表结构说明（与 sql/schema.sql 一一对应）
│   ├── 03-小数据集与人工推演.md # 预测试标准答案（引擎断言以它为准）
│   └── 04-组员交接与任务分配.md # 组员B/C 的任务清单与引擎接口契约
├── sql/
│   └── schema.sql             # 建表脚本（数据库契约：改表必须同步改它）
├── backend/                   # Spring Boot 工程（Maven）
└── frontend/                  # Vue 工程（后续搭建）
```

## 快速开始

（启动步骤在 backend 完成后补充，数据库初始化如下）

```sql
CREATE DATABASE zk_admission DEFAULT CHARACTER SET utf8mb4;
-- 然后在 backend 目录执行建表脚本：
-- mysql -u root -p zk_admission < ../sql/schema.sql
```

## 本地开发（IDEA）

1. 环境：JDK 21、Maven（IDEA 自带亦可）、MySQL 8
2. 打开工程：IDEA → File → Open → 选择 `backend` 目录（**不是项目根目录**），等待 Maven 依赖自动导入
3. 初始化数据库：`CREATE DATABASE zk_admission DEFAULT CHARACTER SET utf8mb4;`，再依次执行 `sql/schema.sql`、`sql/seed-small.sql`
4. 跑测试：`backend/src/test/java` → 右键 Run All Tests（引擎是纯 Java 模块，测试不需要 MySQL 和 Spring 环境）
5. 启动应用：运行 `ZkAdmissionApplication`，默认端口 8080
6. 本地 MySQL 密码不要写进 application.yml，用环境变量 `MYSQL_PASSWORD` 注入（仓库是公开的）

### 引擎包结构（backend/src/main/java/com/gzhu/zkadmission/engine）

| 包 | 职责 |
| --- | --- |
| `engine` | 引擎入口（AdmissionEngine 接口 / DefaultAdmissionEngine 实现）、运行上下文与结果、梯度表工具、批间共享状态 |
| `engine/model` | 快照输入与结果输出，全部为 Java record（不可变） |
| `engine/validator` | 运行前校验 V1-V10 |
| `engine/batch` | 第一/二/三四批投档处理器 |

引擎**禁止依赖 Spring 和数据库**：输入是内存快照、输出是结果列表，JUnit 直接测试。

## 分工（贡献占比）

| 成员 | 占比 | 模块 |
| --- | --- | --- |
| （技术负责人） | 45% | 规则清单/ER 图主导、数据库设计、投档引擎、滑档案例、Git 管理 |
| 组员B | 30% | 前端页面、CRUD 接口、使用与部署说明 |
| 组员C | 25% | 数据生成器、自动化测试、设计报告/测试材料 |

## Git 协作约定

- 分支：`main`（稳定，只合并） / `dev`（集成） / `feature/<模块>-<昵称>`（个人开发）
- 提交信息：`<type>(<scope>): <说明>`，type 用 feat / fix / docs / test / refactor
- 任何功能先开 feature 分支，完成自测后提 PR 到 dev，至少一人 review 后由技术负责人合并
- **改表流程**：先改 `docs/02-数据库设计.md` 和 `sql/schema.sql`，在群里说明，再动代码
- **规则有歧义**：先在 `docs/01-规则清单.md` 里定下来并记录，不得私下按自己理解实现

## 当前进度

- [x] 任务书规则梳理（docs/01）
- [x] ER 图与数据库设计（docs/02 + sql/schema.sql）
- [x] 小数据集与逐轮人工推演（docs/03，预测试标准答案）
- [x] 后端 Maven 骨架 + 引擎接口/DTO/梯度表 + 处理器桩
- [x] 投档引擎核心逻辑实现 + 单元测试（27 用例，含小数据集全流程对照 docs/03）
- [x] 高分滑档案例（调整志愿重跑对照，SlidingCaseTest）
- [ ] 后端 CRUD 与模拟运行接口（组员B，见 docs/04）
- [ ] 前端页面（组员B）
- [ ] 数据生成器 + T01-T12 测试补齐（组员C，见 docs/04）
- [ ] 设计报告 / 部署说明 / 演示材料
