package com.luoter.clipurl.service;

import com.luoter.clipurl.model.Url;
import com.luoter.clipurl.repository.UrlRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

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

    /**
     * 发号起点偏移：62^5 - 1。
     * 序号 1 加上偏移后是 62^5，Base62 正好是 6 位 "100000"，
     * 满足"6 位短码"的约定；偏移不改变唯一性，序号到数字是一一映射。
     */
    private static final long SHORT_CODE_OFFSET = 916_132_831L;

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
     * 数据库的 short_code 唯一索引仍然保留，作为发号器丢数据时的最后一道防线。
     * <p>
     * TODO(安全)：顺序号生成的短码可被枚举；如需防止遍历，可再混入随机因子。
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

        url.setShortCode(encodeBase62(seq + SHORT_CODE_OFFSET));

        // 以数据库返回的对象为准，此时自增主键已回填
        Url savedUrl = urlRepository.save(url);
        return savedUrl.getShortCode();
    }

    /**
     * 按短码查询原始链接，仅"存在且未过期"时返回，否则返回空 Optional。
     */
    public Optional<String> getOriginalUrl(String shortCode) {
        return urlRepository.findByShortCodeAndExpiresAtGreaterThan(shortCode, LocalDateTime.now())
                .map(url -> {
                    // TODO(并发)：读-改-写更新访问次数，高并发下会互相覆盖导致丢计数，
                    // 待改为原子 UPDATE 或 Redis 计数器
                    long current = url.getAccessCount() == null ? 0L : url.getAccessCount();
                    url.setAccessCount(current + 1);
                    urlRepository.save(url);
                    return url.getOriginalUrl();
                });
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
