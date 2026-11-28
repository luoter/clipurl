package com.merak.urlshortener.repository;   // 【包声明】repository 层：只管数据库读写

import com.merak.urlshortener.model.Url;        // 【导入】要操作的实体类
import org.springframework.data.jpa.repository.JpaRepository;   // 【导入】Spring Data JPA 的基础接口
import java.time.LocalDateTime;                 // 【导入】日期时间类型
import java.util.Optional;                      // 【导入】可能为空的返回容器

/**
 * 数据访问接口。
 * 注意：我们只写了接口，没写任何实现类——实现是 Spring Data JPA 在启动时自动生成的。
 * 这是 Spring Data 的核心卖点：只要方法名符合规范，框架就自动生成 SQL。
 */
public interface UrlRepository extends JpaRepository<Url, Long> {
    // 【接口继承】JpaRepository<Url, Long> 两个泛型：
    //   第一个 Url  → 这个 Repository 操作哪个实体
    //   第二个 Long → 这个实体的主键类型
    // 继承之后，自动拥有下面这些方法（不用写一行实现）：
    //   save(entity)          新增或更新
    //   findById(id)          按主键查
    //   findAll()             查全部
    //   deleteById(id)        按主键删
    //   count()               统计数量
    //   existsById(id)        判断是否存在
    // 底层是 Hibernate 生成的实现类，运行时由 Spring 注入到 Service 里。

    Optional<Url> findByShortCodeAndExpiresAtGreaterThan(String shortCode, LocalDateTime now);
    // 【方法名派生查询】Spring 启动时解析这个方法名，自动生成 SQL：
    //   findBy                    → SELECT
    //   ShortCode                 → WHERE short_code = ?
    //   And                       → AND
    //   ExpiresAtGreaterThan      → expires_at > ?
    //   参数按出现顺序对应      → 第一个参数是 shortCode，第二个是 now
    // 生成的实际 SQL：SELECT * FROM url WHERE short_code = ? AND expires_at > ?
    // 返回类型 Optional<Url>：查到了就是有值，查不到是空。
    // 用 Optional 而不是直接返回 Url，是为了强制调用方处理"查不到"的情况，避免 NullPointerException。

    Optional<Url> findByShortCode(String shortCode);
    // 【方法名派生查询】SELECT * FROM url WHERE short_code = ?
    // 给"访问统计"接口用：不过滤过期时间，过期记录也能查到历史访问次数。
}
