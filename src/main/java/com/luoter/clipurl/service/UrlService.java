package com.luoter.clipurl.service;

import com.luoter.clipurl.model.Url;
import com.luoter.clipurl.repository.UrlRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 短链业务层：短码生成、跳转查询、访问统计。
 */
@Service
public class UrlService {

    /** Base62 字符表，短码每一位都按下标从这里取；改表即可扩展进制。 */
    private static final String ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private static final int BASE = ALPHABET.length();

    /** Redis 发号器的 key。不能设置过期时间，否则等于把发号器重置。 */
    private static final String SHORT_CODE_SEQ_KEY = "clipurl:shortcode:seq";

    /** 6 位 Base62 的数值空间：[62^5, 62^6)。 */
    private static final long SHORT_CODE_MIN = 916_132_832L;      // 62^5

    private static final long SHORT_CODE_SPACE = 55_884_102_752L; // 62^6 - 62^5

    /**
     * 仿射置换参数：p = (seq * A + B) mod SPACE。
     * A 必须与 SPACE 互质，seq -> p 才是双射，不同序号不会得到同一个短码。
     * SPACE = 2^5 * 31^5 * 61；这里取奇数且不能被 31、61 整除的 A。
     * 注意：这不是加密，只能打散顺序、防止被按 1、2、3 枚举；
     * 看到连续多个短码的人仍可能反推出 A/B。
     */
    private static final long PERMUTATION_A = 1_000_003L;
    private static final long PERMUTATION_B = 123_456_789L;

    private final UrlRepository urlRepository;
    private final StringRedisTemplate stringRedisTemplate;

    public UrlService(UrlRepository urlRepository, StringRedisTemplate stringRedisTemplate) {
        this.urlRepository = urlRepository;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * 生成短链并落库，返回短码。
     * <p>
     * 号码来源是 Redis 的 INCR：单条命令原子执行，多实例并发也不会拿到重复号；
     * 再经过仿射置换打散顺序，避免短码被按 1、2、3 顺序枚举。
     * 数据库的 short_code 唯一索引仍然保留，作为发号器丢数据时的最后一道防线。
     */
    public String shortenUrl(String originalUrl) {
        Url url = new Url();
        url.setOriginalUrl(originalUrl);

        // Redis 的 INCR 是单条原子命令：并发请求依次拿到不同的号，
        // 从源头避免"同一毫秒生成相同时间戳短码"的竞态。
        Long seq = stringRedisTemplate.opsForValue().increment(SHORT_CODE_SEQ_KEY);
        if (seq == null) {
            // 正常单命令调用不会返回 null；显式失败好过把 null 继续往下传
            throw new IllegalStateException("Redis 发号失败：INCR 返回 null");
        }
        if (seq > SHORT_CODE_SPACE) {
            throw new IllegalStateException("短码空间已用完");
        }

        // 仿射置换：把连续序号打散成不连续的 6 位码；A 与 SPACE 互质保证仍是双射。
        long permuted = Math.floorMod(seq * PERMUTATION_A + PERMUTATION_B, SHORT_CODE_SPACE);
        url.setShortCode(encodeBase62(SHORT_CODE_MIN + permuted));

        // 以数据库返回的对象为准，此时自增主键已回填
        Url savedUrl = urlRepository.save(url);
        return savedUrl.getShortCode();
    }

    /**
     * 按短码查询原始链接，仅"存在且未过期"时返回，否则返回空 Optional。
     * 访问次数用一条原子 UPDATE 自增，避免并发下读-改-写互相覆盖导致丢计数。
     */
    @Transactional
    public Optional<String> getOriginalUrl(String shortCode) {
        LocalDateTime now = LocalDateTime.now();
        int updated = urlRepository.incrementAccessCount(shortCode, now);
        if (updated == 0) {
            return Optional.empty();
        }
        return urlRepository.findByShortCodeAndExpiresAtGreaterThan(shortCode, now)
                .map(Url::getOriginalUrl);
    }

    /**
     * 查询短码的累计访问次数。刻意不过滤过期时间，过期短链也能查到历史数据。
     */
    public Optional<Long> getAccessCount(String shortCode) {
        return urlRepository.findByShortCode(shortCode)
                .map(Url::getAccessCount);
    }

    /**
     * 十进制转 62 进制字符串，按低位到高位取字符，最后反转。
     */
    private String encodeBase62(Long number) {
        // while 循环条件要求 number > 0，0 需要单独处理
        if (number == 0) {
            return String.valueOf(ALPHABET.charAt(0));
        }

        // String 不可变，循环内拼接会产生大量临时对象，故用 StringBuilder
        StringBuilder sb = new StringBuilder();
        while (number > 0) {
            sb.append(ALPHABET.charAt((int) (number % BASE)));
            number = number / BASE;
        }

        return sb.reverse().toString();
    }
}
