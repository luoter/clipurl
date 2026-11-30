package com.luoter.clipurl.repository;

import com.luoter.clipurl.model.Url;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * url 表的数据访问接口。实现类由 Spring Data JPA 在启动时自动生成，方法名按规范映射为 SQL。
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

    /** 短码命中且未过期（short_code = ? AND expires_at > ?）。 */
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

    /** 不过滤过期时间，供访问统计查询历史次数。 */
    Optional<Url> findByShortCode(String shortCode);

    /**
     * 原子自增访问次数：一条 UPDATE 在数据库内完成自增，避免并发下
     * "读出旧值 → 加 1 → 写回"互相覆盖导致丢计数。
     *
     * @return 受影响行数：1 = 短码存在且未过期；0 = 不存在或已过期
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Url u set u.accessCount = u.accessCount + 1 " +
           "where u.shortCode = :shortCode and u.expiresAt > :now")
    int incrementAccessCount(@Param("shortCode") String shortCode, @Param("now") LocalDateTime now);
}
