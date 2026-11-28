package com.merak.urlshortener.model;   // 【包声明】model 层：放数据模型（和数据库表一一对应的类）

import jakarta.persistence.Entity;             // 【导入】@Entity：标记这个类对应一张数据库表
import jakarta.persistence.GeneratedValue;     // 【导入】@GeneratedValue：主键自动生成策略
import jakarta.persistence.GenerationType;     // 【导入】GenerationType：主键生成方式的枚举
import jakarta.persistence.Id;                 // 【导入】@Id：标记哪个字段是主键
import jakarta.persistence.Column;             // 【导入】@Column：配置字段和表列的对应关系
import java.time.LocalDateTime;                // 【导入】日期时间类型

/**
 * URL 实体类（Entity）。
 * 一个对象 = 数据库里的一行记录；一个字段 = 表里的一列。
 * JPA 启动时会根据这个类自动建表（因为配置了 ddl-auto=update）。
 */
@Entity
// 【注解】告诉 JPA："这个类要映射成数据库表"。
// 默认表名 = 类名（url），可以通过 @Table(name="xxx") 改。
// 删掉这个注解，JPA 就不会管这个类，save() 时会报 "Not an entity"。
public class Url {

    @Id
    // 【主键】标记 id 这个字段是表的主键（PRIMARY KEY）。
    // 一张表必须有且只有一个主键。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【自增主键】交给数据库自己生成。
    // IDENTITY 具体是：数据库建表时用 AUTO_INCREMENT（H2/MySQL 都是这个），插入时不用管 id，数据库自动 +1。
    // 其他策略：AUTO（让 JPA 自己选）、SEQUENCE（Oracle 常用）、TABLE（用一张表模拟序列）。
    private Long id;
    // 【字段】主键。用包装类型 Long 而不是基本类型 long，因为新建对象时 id 是 null，
    // JPA 靠"id 是否为 null"来判断该 INSERT 还是 UPDATE。

    @Column(nullable = false)
    // 【列配置】nullable = false 表示这一列 NOT NULL，不能存空值。
    // 默认列名 = 字段名（originalUrl 会变成 original_url）。
    private String originalUrl;
    // 【字段】用户提交的原始长链接。

    @Column(nullable = false, unique = true)
    // 【列配置】nullable = false：不能为空
    //           unique = true：这一列的值必须唯一（数据库层面会建唯一索引）
    // ⚠️ 这个唯一约束就是"最后一关"：如果两人生成了相同短码，第二个插入会直接抛异常。
    // 它保证数据正确，但异常会抛给用户，体验不好——所以最好在代码层面先避免冲突。
    private String shortCode;
    // 【字段】生成的短码，例如 "1aB3xK"。

    @Column(nullable = false)
    // 【列配置】创建时间不能为空。
    private LocalDateTime createdAt;
    // 【字段】这条记录是什么时候创建的。

    @Column(nullable = false)
    // 【列配置】过期时间不能为空。
    private LocalDateTime expiresAt;
    // 【字段】什么时候过期。过期后访问会查不到，跳回首页。

    @Column(nullable = false)
    // 【列配置】访问次数不能为空。JPA 启动时会把这一列加到表里（ddl-auto=update）。
    private Long accessCount = 0L;
    // 【字段】这条短链被访问了多少次。初始值 0，每次跳转时 +1 并保存。
    // 注意：这是"读-改-写"更新，高并发下可能丢计数；后面可以用原子 UPDATE 或 Redis 计数器优化。

    public Url() {
        // 【无参构造器】JPA 规范要求实体类必须有一个 public 的无参构造器，
        // 因为它要用反射创建对象。删掉它，启动就会报错。
        this.createdAt = LocalDateTime.now();
        // 【初始化】创建对象时自动记录当前时间。

        this.expiresAt = this.createdAt.plusDays(7); // 默认7天有效期
        // 【计算过期时间】在创建时间基础上加 7 天。
        // 注意：这个值只在 new Url() 时设置一次，之后不会自动变化。
    }

    // ============================================================
    // 下面是 getter / setter：
    // JPA 和 Spring 都通过它们读写字段（而不是直接访问 private 字段）。
    // 命名规则是固定的：getXxx / setXxx，框架靠反射按名字找。
    // 这些方法没有业务逻辑，所以不逐行注释——它们只做"取值"和"赋值"两件事。
    // ============================================================

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    public void setOriginalUrl(String originalUrl) {
        this.originalUrl = originalUrl;
    }

    public String getShortCode() {
        return shortCode;
    }

    public void setShortCode(String shortCode) {
        this.shortCode = shortCode;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Long getAccessCount() {
        return accessCount;
    }

    public void setAccessCount(Long accessCount) {
        this.accessCount = accessCount;
    }
}
