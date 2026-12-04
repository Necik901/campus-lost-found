# 校园失物招领管理系统 · FindIt

> 一套开箱即用的校园失物招领后端 + 轻量 Web 前端，聚焦「信息分散、认领低效」两个真实痛点：
> 发布即自动匹配，认领全程状态机驱动，全过程可追溯。

![Java](https://img.shields.io/badge/Java-17-007396?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2-6DB33F?logo=springboot&logoColor=white)
![License](https://img.shields.io/badge/license-MIT-blue.svg)
![Tests](https://img.shields.io/badge/tests-32%20passed-brightgreen)
![CI](https://github.com/Necik901/campus-lost-found/actions/workflows/ci.yml/badge.svg)

## 界面预览

| 信息广场 | 匹配结果 |
| --- | --- |
| ![首页](docs/screenshots/home.png) | ![详情](docs/screenshots/match.png) |

左：失物 / 招领统一检索，已匹配的信息带橙色标记。
右：发布后自动给出候选与可解释的打分（文本相似度、分类、地点、时间间隔）。

---

## 目录

- [为什么做这个项目](#为什么做这个项目)
- [功能特性](#功能特性)
- [快速开始](#快速开始)
- [系统设计](#系统设计)
  - [领域模型](#领域模型)
  - [智能匹配算法](#智能匹配算法)
  - [订单状态机](#订单状态机)
  - [并发与一致性](#并发与一致性)
- [API 一览](#api-一览)
- [项目结构](#项目结构)
- [测试](#测试)
- [部署到 MySQL](#部署到-mysql)
- [Roadmap](#roadmap)
- [License](#license)

---

## 为什么做这个项目

校园里每天都有物品遗失，但信息往往散落在微信群、表白墙、QQ 群里：**失主看不到招领，拾获者找不到失主**。
本系统把这条链路标准化：

| 痛点 | 本项目的解法 |
| --- | --- |
| 信息分散，靠人工翻群 | 统一发布入口 + 分类/关键词检索 + 分页浏览 |
| 失主与拾获者互相看不见 | 发布即触发**多维加权匹配**，主动推送高相似度候选 |
| 认领靠口头约定，容易扯皮 | **认领订单 + 凭证描述 + 审核留痕**，全程可追溯 |
| 同一物品被多人争抢 | 审核通过即锁定物品，其余申请**自动失效** |
| 状态混乱（谁拿走了？） | **订单状态机**约束流转，非法操作直接拦截 |

## 功能特性

- **信息发布**：失物 / 招领双类型，支持分类、颜色特征、地点、时间、联系方式；发布后即时返回匹配候选。
- **智能匹配**：中文 bigram 文本相似度 + 分类 + 地点 + 时间四维加权打分，输出可解释的匹配理由。
- **认领流程**：申请（附凭证）→ 审核通过 / 驳回 → 确认归还 → 闭环；支持取消与超时自动失效。
- **状态管理**：物品 6 态、订单 6 态，全部由显式状态机驱动，非法流转抛业务异常。
- **并发安全**：物品与订单均带 `@Version` 乐观锁，杜绝「一件物品被两人同时认领」。
- **数据看板**：待认领数量、成功归还数、认领完成率等指标。
- **内置前端**：零构建的 HTML/CSS/JS 单页，启动即可在浏览器操作全流程。
- **开箱即跑**：默认 H2 内存库，无需安装任何数据库；切 MySQL 只改一个 profile。

## 快速开始

环境要求：**JDK 17+**、**Maven 3.8+**

```bash
git clone https://github.com/Necik901/campus-lost-found.git
cd campus-lost-found
mvn spring-boot:run
```

浏览器打开 <http://localhost:8080> 即可使用。

演示账号（启动时自动初始化 8 条物品信息与 2 条待审核订单）：

| 角色 | 账号 | 密码 | 说明 |
| --- | --- | --- | --- |
| 学生 | `zhangsan` | `123456` | 有 2 条待审核申请 |
| 学生 | `lisi` | `123456` | 发布了招领信息，可审核 |
| 学生 | `wangwu` | `123456` | 发布了多条招领信息 |
| 管理员 | `admin` | `admin123` | 可查看全部订单 |

关闭演示数据：`lostfound.demo-data=false`（或 `--lostfound.demo-data=false`）。

H2 控制台：<http://localhost:8080/h2-console>，JDBC URL `jdbc:h2:mem:lostfound`，用户名 `sa`，密码留空。

## 系统设计

### 领域模型

```mermaid
classDiagram
    class User {
        +Long id
        +String username
        +String passwordHash
        +String realName
        +String studentNo
        +UserRole role
    }

    class Item {
        +Long id
        +String itemNo
        +ItemType type
        +String title
        +String description
        +ItemCategory category
        +String color
        +String location
        +LocalDateTime eventTime
        +ItemStatus status
        +Long publisherId
        +Long version
        +fullText() String
    }

    class ClaimOrder {
        +Long id
        +String orderNo
        +Long itemId
        +Long applicantId
        +Long ownerId
        +String proof
        +OrderStatus status
        +String auditRemark
        +LocalDateTime auditedAt
        +LocalDateTime completedAt
    }

    class MatchRecord {
        +Long id
        +Long lostItemId
        +Long foundItemId
        +double score
        +double textScore
        +double categoryScore
        +double locationScore
        +double timeScore
        +String reason
        +MatchStatus status
    }

    User "1" --> "0..*" Item : 发布
    User "1" --> "0..*" ClaimOrder : 申请
    Item "1" --> "0..*" ClaimOrder : 被认领
    Item "1" --> "0..*" MatchRecord : 失物侧
    Item "1" --> "0..*" MatchRecord : 招领侧
```

关键取舍：**失物与招领共用 `Item` 实体**，用 `type` 区分。这样匹配算法只需比较同一实体的两个实例，
状态流转、下架、检索逻辑全部复用，避免了两张表的对称冗余。

### 智能匹配算法

匹配的目标是回答一个问题：*这条招领信息，是不是在说我丢的那件东西？*

系统对每条新信息，取出**对向类型**且仍有效的候选（粗筛：时间窗口 ±60 天、排除自己发布的），
逐条计算四维得分：

$$
\text{score} = 0.45 \times S_{text} + 0.20 \times S_{category} + 0.15 \times S_{location} + 0.20 \times S_{time}
$$

| 维度 | 计算方式 | 权重依据 |
| --- | --- | --- |
| 文本 $S_{text}$ | 标题与全文的字符二元组 Jaccard 相似度，标题权重 0.65；颜色一致 +0.12，冲突 ×0.85 | 最能判断「是不是同一件东西」 |
| 分类 $S_{category}$ | 相同 1.0；任一方为「其他」0.5；否则 0.1 | 强约束但可能选错，不能一票否决 |
| 地点 $S_{location}$ | 完全相同 1.0；包含关系 0.9；同校园地标（图书馆/食堂…）0.8 | 物品可能被移动，权重不宜过高 |
| 时间 $S_{time}$ | 拾获晚于丢失：6h 内 1.0 → 24h 0.9 → 3d 0.65 → 7d 0.4；**拾获早于丢失 0.15** | 时间倒挂基本可判定不是同一物品 |

**为什么用 bigram 而不是分词？** 校园失物描述普遍只有十几个字，且夹杂型号、颜色等非规范表达。
引入 HanLP/jieba 会带来十几 MB 词典与额外启动开销，而 bigram + Jaccard 无需词典即可捕捉词序信息，
在「黑色华为耳机」vs「华为黑色蓝牙耳机」这类改写上表现足够好。若后续数据量上涨，可将
`TextSimilarity` 替换为向量检索（如 Milvus + Embedding），接口保持不变。

得分 ≥ `lostfound.match.threshold`（默认 0.55）才落库，并生成人类可读的 `reason`：

```
文本相似 0.62；分类一致（电子产品）；地点相近（图书馆三楼自习室 / 图书馆三楼自习室）；时间间隔 2.0 小时
```

### 订单状态机

```mermaid
stateDiagram-v2
    [*] --> PENDING : 提交申请
    PENDING --> APPROVED : 审核通过
    PENDING --> REJECTED : 驳回
    PENDING --> CANCELLED : 取消
    PENDING --> EXPIRED : 超时 3 天
    APPROVED --> COMPLETED : 确认归还
    APPROVED --> CANCELLED : 取消（物品回退）
    APPROVED --> EXPIRED : 超时未交接
    COMPLETED --> [*]
    REJECTED --> [*]
    CANCELLED --> [*]
    EXPIRED --> [*]
```

状态机用「当前状态 × 事件 → 下一状态」的显式转换表实现，而非散落在业务代码里的 `if/else`：

```java
OrderStatus next = stateMachine.next(order.getStatus(), OrderEvent.APPROVE); // 非法流转直接抛 BizException
```

好处是：新增状态只需改一张表；接口可以返回 `allowedActions`，前端据此渲染可用按钮，前后端状态认知不可能不一致。

物品状态随订单联动：

| 订单事件 | 物品状态变化 |
| --- | --- |
| 提交申请 | 不变（允许多人竞争，物品仍可被申请） |
| 审核通过 | `PUBLISHED/MATCHED` → `CLAIMED`，同物品其他 `PENDING` 订单自动 `REJECTED` |
| 确认归还 | `CLAIMED` → `CLOSED` |
| 取消已通过订单 | `CLAIMED` → `PUBLISHED` |

### 并发与一致性

「同一件物品被两个人同时点通过」是这个系统最容易出错的地方，项目用三层防护：

1. **乐观锁**：`Item` 与 `ClaimOrder` 均带 `@Version`，并发更新时后提交者抛
   `ObjectOptimisticLockingFailureException`，由全局异常处理器转为 409 语义的友好提示。
2. **状态二次校验**：审核通过前重新读取物品状态，`isClaimable()` 为假则拒绝，避免脏写。
3. **竞争订单失效**：一条订单通过后，同物品其余 `PENDING` 订单在同一事务内批量置为 `REJECTED`。

此外，订单创建有 `existsByItemIdAndApplicantIdAndStatusIn` 幂等校验，防止用户重复提交。

## API 一览

统一响应结构：

```json
{ "code": 0, "message": "success", "data": { } }
```

`code`：0 成功，1001 参数错误，1002 未登录，1003 无权限，1004 不存在，1005 冲突，1006 状态非法。

| 方法 | 路径 | 说明 | 鉴权 |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | 注册 | 否 |
| POST | `/api/auth/login` | 登录，返回 token | 否 |
| POST | `/api/auth/logout` | 登出 | 是 |
| GET | `/api/auth/me` | 当前用户 | 是 |
| POST | `/api/items` | 发布信息（返回匹配结果） | 是 |
| GET | `/api/items` | 分页检索（type/category/status/keyword） | 游客可读 |
| GET | `/api/items/{id}` | 详情 | 游客可读 |
| PUT | `/api/items/{id}` | 编辑并重新匹配 | 是 |
| PUT | `/api/items/{id}/status` | 下架 / 重新上架 | 是 |
| GET | `/api/items/{id}/matches` | 该信息的匹配候选 | 游客可读 |
| GET | `/api/matches/hot` | 全站高分匹配榜 | 游客可读 |
| POST | `/api/matches/{id}/confirm` | 确认匹配 | 是 |
| POST | `/api/matches/{id}/ignore` | 忽略匹配 | 是 |
| POST | `/api/orders` | 提交认领申请 | 是 |
| GET | `/api/orders/mine` | 我发起的申请 | 是 |
| GET | `/api/orders/received` | 我收到的申请 | 是 |
| GET | `/api/orders` | 全部订单（管理员） | 管理员 |
| PUT | `/api/orders/{id}/audit` | 审核通过 / 驳回 | 发布者/管理员 |
| PUT | `/api/orders/{id}/complete` | 确认归还 | 发布者/管理员 |
| PUT | `/api/orders/{id}/cancel` | 取消订单 | 相关方/管理员 |
| GET | `/api/stats/overview` | 看板统计 | 否 |

调用示例：

```bash
# 登录
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"zhangsan","password":"123456"}' | grep -oP '(?<="token":")[^"]+')

# 发布失物（响应中直接带回匹配到的招领信息）
curl -s -X POST http://localhost:8080/api/items \
  -H "X-Token: $TOKEN" -H 'Content-Type: application/json' \
  -d '{"type":"LOST","title":"丢失黑色蓝牙耳机","description":"充电盒有划痕","category":"ELECTRONICS","color":"黑色","location":"图书馆三楼自习室"}'
```

## 项目结构

```
campus-lost-found
├── src/main/java/com/campus/lostfound
│   ├── common/              统一响应、分页、异常与错误码
│   ├── config/              登录拦截、Token、演示数据、定时任务
│   ├── controller/          REST 接口
│   ├── domain
│   │   ├── entity/          User / Item / ClaimOrder / MatchRecord
│   │   └── enums/           类型、状态、事件
│   ├── dto/                 请求 / 响应对象
│   ├── repository/          Spring Data JPA 仓储
│   └── service
│       ├── match/           文本相似度、加权打分器
│       ├── statemachine/    订单状态机
│       └── *.java           认证、信息、匹配、订单、统计
├── src/main/resources
│   ├── application.yml      H2 默认配置
│   ├── application-mysql.yml
│   └── static/              内置前端（无需构建）
└── src/test/java            单元测试 + 集成测试
```

## 测试

```bash
mvn test
```

| 测试类 | 覆盖内容 |
| --- | --- |
| `TextSimilarityTest` | 同义改写高分、无关文本低分、归一化、空值兜底 |
| `MatchScorerTest` | 高匹配命中、时间倒挂降权、分类不符、同地标识别、OTHER 中性处理 |
| `OrderStateMachineTest` | 全部合法流转（参数化）、非法流转拦截、终态无出边 |
| `ClaimFlowIntegrationTest` | 发布→匹配→申请→审核→完成全链路；重复申请、认领自己的物品、竞争订单自动驳回、取消回退、超时失效 |

## 部署到 MySQL

1. 建库：

```sql
CREATE DATABASE campus_lost_found DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
```

2. 修改 `src/main/resources/application-mysql.yml` 中的账号密码，然后：

```bash
mvn clean package -DskipTests
java -jar target/campus-lost-found-1.0.0.jar --spring.profiles.active=mysql
```

3. 生产环境请务必：
   - 关闭演示数据（`lostfound.demo-data=false`）
   - 将 `PasswordHasher` 替换为 BCrypt / Argon2
   - 将内存 `TokenStore` 替换为 Redis 或 JWT
   - 通过反向代理配置 HTTPS

## Roadmap

- [ ] 图片上传与对象存储（当前 `images` 字段预留）
- [ ] 匹配算法升级为 Embedding + 向量检索
- [ ] 站内消息 / 邮件通知
- [ ] 认领凭证图片留存与线上核验
- [ ] 管理端数据导出与黑名单机制

## License

[MIT](LICENSE)

---

想了解几个关键取舍的来龙去脉（为什么失物招领共用一张表、匹配算法怎么从 0.199 调到 0.48、
为什么选乐观锁），可以看 [docs/DESIGN.md](docs/DESIGN.md)。
