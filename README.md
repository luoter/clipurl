# ClipURL · 视频分享短链服务

把长视频链接压缩成 6 位短码，方便在课程群、社群里分享，并记录每条短链被打开的次数。

## 项目背景

课程群和社群里发视频链接时，原链接经常带一长串追踪参数，发出去被折叠或被截断。ClipURL 用来解决这个问题：生成短链、一键复制、记录访问次数，方便判断资料的实际传播效果。

## 功能

- 长链接转短链（Base62 编码）
- 访问短链 302 重定向到原始地址
- 短链有效期管理（默认 7 天）
- 访问次数统计
- Web 页面：生成短链、一键复制

## 技术栈

| 组件 | 版本 | 用途 |
|---|---|---|
| Java | 17 | 运行环境 |
| Spring Boot | 3.2.3 | Web 框架 |
| Spring Data JPA | 3.2.3 | 数据访问 |
| MySQL | 8.0 | 持久化存储 |
| H2 | 2.x | 本地测试备用 |
| Thymeleaf | 3.x | 页面渲染 |

## 快速开始

### 1. 准备数据库

```sql
CREATE DATABASE IF NOT EXISTS clipurl
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

### 2. 修改配置

`src/main/resources/application.properties` 填上自己的数据库账号：

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/clipurl?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=utf8
spring.datasource.username=root
spring.datasource.password=你的密码
```

### 3. 启动

```bash
mvn spring-boot:run
```

浏览器打开 http://localhost:8080

## 核心设计

### 短码生成

把时间戳转成 62 进制字符串（`0-9a-zA-Z`），13 位十进制可以压到 8 位左右。

为什么不用 UUID：UUID 是 32 位十六进制，太长，而且包含 `-`，不适合放在 URL 路径里。Base62 只含数字和字母，短且可读。

### 重定向状态码

用 **302 临时重定向**，不用 301。301 会被浏览器缓存，第二次访问不再经过服务器，访问统计会丢失，短链也无法修改。

### 数据表

```sql
CREATE TABLE url (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  original_url VARCHAR(2048) NOT NULL,
  short_code VARCHAR(16) NOT NULL UNIQUE,
  created_at DATETIME NOT NULL,
  expires_at DATETIME NOT NULL,
  access_count BIGINT
);
```

`short_code` 上有唯一索引，防止并发下写出重复短码。

## 后续计划

- [ ] 切换到 MySQL 持久化
- [ ] 短码生成改为 MurmurHash + 布隆过滤器，解决并发重复
- [ ] 接入 Redis 缓存，降低数据库压力
- [ ] 访问统计改为原子自增，解决并发丢计数
- [ ] 参数校验与全局异常处理
- [ ] 部署与压测

## 致谢

短链的基础设计参考了开源社区的若干实现，本项目在其基础上做了业务场景调整、访问统计改造和并发问题修复。

## License

MIT
