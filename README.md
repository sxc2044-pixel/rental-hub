# 校园安居

面向学生租客、房东和管理员的租房信息管理系统。学生可以在广州和深圳筛选房源、预约看房及申请租赁。房东管理本人房源、合同、账单、维修和退租，管理员审核房源并维护平台数据。

## 本地演示

需要 JDK 21 和 Maven。Windows 用户在项目根目录运行：

```powershell
mvn -B -ntp verify
.\scripts\start.ps1 -Profile demo
```

浏览器访问 `http://127.0.0.1:8080`。演示配置使用 H2 文件库，扩充目录默认启用。首次初始化完成后共40套房源，其中广州33套与深圳6套已上架，另有1套待审核。再次启动保留业务记录及已有归属。

| 角色 | 演示账号 | 演示密码 |
| --- | --- | --- |
| 学生 | `2023100513` | `Student123!` |
| 管理员 | `admin` | `Admin123!` |
| 房东 | `demo-landlord-1` 至 `demo-landlord-6` | `Landlord123!` |

| 房东账号 | 深圳区域 | 房源 |
| --- | --- | --- |
| `demo-landlord-1` | 南山区 | 学府路采光一居 |
| `demo-landlord-2` | 福田区 | 梅林明亮两居 |
| `demo-landlord-3` | 宝安区 | 西乡独卫单间 |
| `demo-landlord-4` | 龙华区 | 红山书房一居 |
| `demo-landlord-5` | 龙岗区 | 大运通透三居 |
| `demo-landlord-6` | 罗湖区 | 翠竹舒适两居 |

示例姓名、位置和房源仅供演示，网络配图与示例地址没有实际对应关系。

## MySQL 或 MariaDB 部署

将 [本机配置示例](config/application-local.example.properties) 复制为 `config/application-local.properties`，填写数据库地址、账号和密码。首次建库时配置 `ADMIN_PASSWORD`，保持 `SEED_DEMO=false` 和 `SEED_CATALOG=false`。运行 `scripts/start.ps1 -Profile mysql` 或 `-Profile mariadb`，也可双击 `启动项目.cmd` 使用 MySQL。配置文件保存在本机。 [Kali 部署与备份](docs/Kali部署与备份.md)

项目测试数据库可显式设置 `SEED_SHENZHEN=true`，并通过私有配置或环境变量设置 `SHENZHEN_LANDLORD_PASSWORD`。初始化密码至少12个字符，含字母和数字。启动时事务内写入六个样例账号与房源，持久化标记避免重复初始化。现有房源由增量迁移补充城市，初始值为广州。

## 房源目录与权限

- 首页提供城市切换、区域与户型筛选、预设预算、可展开的自定义租金及面积、排序和分页。卡片突出城市、区域、月租、面积、户型和通勤信息。 [前端设计说明](docs/前端设计说明.md)
- `GET /api/houses` 接受可选 `city` 及原有组合筛选，`GET /api/houses/locations` 返回已上架房源的城市及区域组合。房源编辑保留审核流程。
- 学生可申请租赁已上架的房东房源。房东处理本人房源的申请，双方在账号核验后分别确认合同。系统校验资源归属和敏感操作的 CSRF 令牌。合同页面可打印，账单记录线下结清。 [房东角色设计](docs/房东角色需求与设计.md) [合同与电子确认](docs/合同与电子确认说明.md)

## 测试与项目材料

| 内容 | 位置 |
| --- | --- |
| 应用与页面 | `src/main/java`、`src/main/resources/static` |
| 数据库定义 | `src/main/resources/schema.sql` |
| 自动化测试 | `src/test/java` |
| UML 模型 | [docs/diagrams](docs/diagrams) |
| 缺陷与回归 | [缺陷记录](docs/缺陷跟踪.md) |
| 运行与验收脚本 | [scripts](scripts) |

`mvn -B -ntp verify` 运行78项测试，覆盖基础规则、业务流程、房东归属、城市组合筛选、样例幂等性和隔离性能测试。结果生成到 `target/surefire-reports`、`target/site/jacoco` 和 `target/evidence`。

运行 `node scripts/design-check.cjs` 可验证320、390、768和1440像素下的首页与详情，需先启动示例服务并安装 Playwright。支持通过 `BASE_URL`、`PLAYWRIGHT_MODULE` 和 `CHROME_PATH` 选择被测地址和本机浏览器。

![深圳城市筛选与房源目录](docs/evidence/shenzhen-catalog.png)

设计资料见 [图片来源与使用说明](docs/图片来源与使用说明.md)、[贝壳深圳租房](https://sz.zu.ke.com/zufang)、[Airbnb 搜索帮助](https://www.airbnb.com/help/article/252) 和 [Zillow Rentals](https://zillow.zendesk.com/hc/en-us/articles/203602770-Zillow-Rentals-for-iOS)。实现参考 [Spring Boot](https://docs.spring.io/spring-boot/3.5/system-requirements.html) 及 [Spring PetClinic](https://github.com/spring-projects/spring-petclinic) 的分层示例。
