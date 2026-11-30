package com.luoter.clipurl.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import org.hibernate.annotations.Collate;
import java.time.LocalDateTime;

/**
 * url 表实体。JPA 依据字段自动建表（依赖 ddl-auto=update）。
 */
@Entity
public class Url {

    /** 自增主键。用包装类型 Long：新建对象时 id 为 null，JPA 据此区分 INSERT 与 UPDATE。 */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 2048)
    private String originalUrl;

    // 数据库层面的唯一索引是短码重复的最后一道防线，冲突时抛出异常而不是写坏数据。
    // Base62 同时包含大小写字母，而 MySQL 默认排序规则通常大小写不敏感
    // （utf8mb4_unicode_ci 会把 10000a 和 10000A 视为相等），会把不同短码误判为重复。
    // 固定 utf8mb4_bin 后按字节比较，保证短码大小写敏感。
    @Collate("utf8mb4_bin")
    @Column(nullable = false, unique = true)
    private String shortCode;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private Long accessCount = 0L;

    /** JPA 通过反射创建实体，必须保留公开无参构造器。 */
    public Url() {
        this.createdAt = LocalDateTime.now();
        this.expiresAt = this.createdAt.plusDays(7); // 默认 7 天有效期
    }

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
