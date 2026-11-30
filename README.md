# ClipURL · 视频分享短链服务

把长视频链接压缩成 6 位短码，方便在课程群、社群里分享，并记录每条短链被打开的次数。

## 项目背景

课程群和社群里发视频链接时，原链接经常带一长串追踪参数，发出去被折叠或被截断。ClipURL 用来解决这个问题：生成短链、一键复制、记录访问次数，方便判断资料的实际传播效果。

## 功能

- 长链接转短链（Redis 原子发号 + 仿射置换 + Base62 编码，固定 6 位）
- 访问短链 302 重定向到原始地址
- 短链有效期管理（默认 7 天）
- 访问次数统计（数据库原子自增）
- Web 页面：生成短链、一键复制

## 技术栈

| 组件 | 版本 | 用途 |
|---|---|---|
| Java | 17 | 运行环境 |
| Spring Boot | 3.2.3 | Web 框架 |
| Spring Data JPA | 3.2.3 | 数据访问 |
| MySQL | 8.0 | 持久化存储 |
| Redis | 6.0 | 短码原子发号、AOF 持久化 |
| H2 | 2.x | 本地测试备用 |
| Thymeleaf | 3.x | 页面渲染 |

## 快速开始

### 1. 准备数据库

```sql
CREATE DATABASE IF NOT EXISTS clipurl
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

### 2. 启动 Redis

短码发号依赖 Redis。Windows 本地开发时，Redis 跑在 WSL 里：

```bash
wsl -d Ubuntu-22.04 -u root service redis-server start
wsl -d Ubuntu-22.04 -u root redis-cli ping   # PONG

# 建议开启 AOF，避免 Redis 重启/崩溃后计数器回退导致重复发号
wsl -d Ubuntu-22.04 -u root redis-cli config set appendonly yes
wsl -d Ubuntu-22.04 -u root redis-cli config rewrite
```

### 3. 修改配置

`src/main/resources/application.properties` 填上自己的数据库账号；Redis 默认连接本机 `6379`：

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/clipurl?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=utf8
spring.datasource.username=root
spring.datasource.password=你的密码

spring.data.redis.host=127.0.0.1
spring.data.redis.port=6379
```

### 4. 启动

```bash
mvn spring-boot:run
```

浏览器打开 http://localhost:8080

## 核心设计

### 短码生成

短码的号码来源是 Redis 的 `INCR clipurl:shortcode:seq`：

- `INCR` 是单条原子命令，并发请求会依次拿到不同的号，不会像时间戳那样在同一毫秒撞车。
- 序号先经过仿射置换 `p = (seq * A + B) mod (62^6 - 62^5)`，再映射到 `[62^5, 62^6)` 做 Base62 编码。A 与空间大小互质，保证不同序号不会得到同一个短码，同时短码不是 `100000`、`100001` 这种连续值；在 `62^6` 之前固定为 6 位，约 559 亿个短码。
- 仿射置换不是加密：它能防顺序遍历，但不能防有意的逆向；生产级可换带密钥的 Feistel/FPE，或随机短码 + 唯一索引重试。
- Redis key 不设置过期时间；开启 AOF 持久化，保证重启后计数器不回退。
- 数据库的 `short_code` 唯一索引保留，作为发号器故障时的最后一道防线。

为什么不用时间戳：同一毫秒内的并发请求会生成相同短码；而且时间戳递增，短码可被顺序枚举。

为什么不用 UUID：UUID 是 32 位十六进制，太长，而且包含 `-`，不适合放在 URL 路径里。Base62 只含数字和字母，短且可读。

### 短码大小写与排序规则

Base62 同时包含大小写字母，所以 `short_code` 列必须使用**大小写敏感**的排序规则
（`utf8mb4_bin`）。MySQL 默认的 `utf8mb4_unicode_ci` 会把 `10000a` 和 `10000A`
视为同一个值，导致唯一索引把两个不同短码误判为重复。实体上用
`@Collate("utf8mb4_bin")` 固定，已有库执行：

```sql
ALTER TABLE url
  MODIFY short_code VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL;
```

### 访问统计

每次跳转用一条原子 SQL 自增，而不是在 Java 里“读出来 → 加 1 → 写回”：

```sql
UPDATE url SET access_count = access_count + 1
WHERE short_code = ? AND expires_at > ?
```

对应 `UrlRepository.incrementAccessCount`（`@Modifying` + `@Query`），
`UrlService.getOriginalUrl` 加 `@Transactional`。受影响行数为 0 表示短码不存在或已过期。

### 重定向状态码

用 **302 临时重定向**，不用 301。301 会被浏览器缓存，第二次访问不再经过服务器，访问统计会丢失，短链也无法修改。

### 数据表

```sql
CREATE TABLE url (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  original_url VARCHAR(2048) NOT NULL,
  short_code VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
  created_at DATETIME NOT NULL,
  expires_at DATETIME NOT NULL,
  access_count BIGINT NOT NULL,
  UNIQUE KEY uk_short_code (short_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

`short_code` 上有唯一索引，防止并发下写出重复短码；排序规则必须是
`utf8mb4_bin`，否则大小写不同的短码会被误判为重复。

## 后续计划

- [x] 切换到 MySQL 持久化
- [x] 短码生成改为 Redis `INCR` 原子发号，解决同毫秒并发重复
- [x] 修复 `short_code` 大小写不敏感排序规则导致的唯一索引误判
- [x] 访问统计改为原子 UPDATE，解决并发丢计数
- [x] 顺序短码加入仿射置换，降低被遍历的风险
- [x] 删除未使用的 `UrlRequest`
- [ ] 接入 Redis 缓存，降低数据库压力
- [ ] 参数校验与全局异常处理
- [ ] 日志与接口文档
- [ ] 部署与压测

## 致谢

短链的基础设计参考了开源社区的若干实现，本项目在其基础上做了业务场景调整、访问统计改造和并发问题修复。

## License

MIT
