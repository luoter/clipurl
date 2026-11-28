package com.merak.urlshortener.service;   // 【包声明】service 层：放业务逻辑，是"真正干活"的地方

import com.merak.urlshortener.model.Url;                  // 【导入】数据库实体类 Url
import com.merak.urlshortener.repository.UrlRepository;  // 【导入】数据访问接口（负责读写数据库）
import org.springframework.beans.factory.annotation.Autowired;  // 【导入】@Autowired（注：本类没用到，已经改用构造器注入）
import org.springframework.stereotype.Service;           // 【导入】@Service 注解

import java.time.LocalDateTime;   // 【导入】不带时区的日期时间类，用来判断"是否过期"
import java.util.Optional;        // 【导入】Optional：一个可能为空的容器，逼着你处理"查不到"的情况

/**
 * 业务逻辑层。
 * 短链的核心算法（Base62 编码）和查询逻辑都在这里。
 */
@Service
// 【注解】@Service 告诉 Spring："把这个类创建成 Bean"。
// 它和 @Controller 本质一样（都是 @Component 的特化），区别只是"语义"——一看就知道这是业务层。
public class UrlService {

    private static final String ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    // 【字符表】62 个字符：0-9（10 个）+ a-z（26 个）+ A-Z（26 个）= 62。
    // 短码里出现的每个字符，都从这张表里按"下标"取。
    // 为什么是 62？因为 62 进制下每一位能表示 62 种可能，短码能压得尽量短。
    //   自增 ID 用十进制表示要 7 位（1000000），转成 62 进制只要 4 位（比如 "4c92"）。

    private static final int BASE = ALPHABET.length();
    // 【进制基数】就是 62。写成 ALPHABET.length() 而不是直接写 62，是为了"改一处生效"：
    // 以后如果想扩到 64 进制（加上 + 和 /），只要改 ALPHABET，BASE 自动跟着变。

    private final UrlRepository urlRepository;

    public UrlService(UrlRepository urlRepository) {
        // 【构造器注入】Spring 自动把 UrlRepository 的实现类传进来。
        // 注意：我们没有写任何实现类——Spring Data JPA 会在启动时自动生成实现。
        this.urlRepository = urlRepository;
    }

    /**
     * 生成短链接。
     * 当前实现：取当前毫秒时间戳 → 转 62 进制 → 当作短码。
     */
    public String shortenUrl(String originalUrl) {
        Url url = new Url();
        // 【创建实体】new 一个 Url 对象，准备往数据库里存。

        url.setOriginalUrl(originalUrl);
        // 【赋值】把用户提交的长链接设置进去。

        long tempId = System.currentTimeMillis();
        // 【取时间戳】System.currentTimeMillis() 返回从 1970-01-01 00:00:00 UTC 到现在的毫秒数。
        // 现在大约是 1.7 万亿（13 位数字）。
        // 用时间戳当"编号"的好处：不用查数据库就知道一个没被用过的号。
        // ⚠️ 这里藏着两个问题（面试会追问，也是你的改造点）：
        //   1. 同一毫秒内来两个请求，会拿到相同的时间戳 → 生成相同短码 → 数据库唯一约束报错
        //   2. 时间是递增的，别人可以按顺序猜到短码，短链的"随机性"没了

        String shortCode = encodeBase62(tempId);
        // 【转短码】把 13 位数字转成 62 进制字符串，长度会缩到 8 位左右。

        url.setShortCode(shortCode);
        // 【赋值】短码也存进实体。

        Url savedUrl = urlRepository.save(url);
        // 【存库】save() 是 JpaRepository 自带的方法：
        //   如果 id 为空 → 执行 INSERT；如果 id 有值 → 执行 UPDATE。
        // 返回的是"保存后的对象"，此时 id 已经被数据库自动填上（自增主键）。
        // 这里用 savedUrl 而不是 url，是严谨写法——以数据库返回的结果为准。

        return savedUrl.getShortCode();
        // 【返回】把短码交给 Controller。
    }

    /**
     * 根据短码查原始链接。
     * 只有"存在且没过期"才返回，否则返回空 Optional。
     */
    public Optional<String> getOriginalUrl(String shortCode) {
        return urlRepository.findByShortCodeAndExpiresAtGreaterThan(shortCode, LocalDateTime.now())
                // 【查库】这个方法名是 Spring Data JPA 的"方法名派生查询"：
                //   findBy           → 查询
                //   ShortCode        → 条件1：short_code = 传入的短码
                //   And              → 并且
                //   ExpiresAtGreaterThan → 条件2：expires_at > 传入的时间
                // Spring 启动时解析方法名，自动生成 SQL：
                //   SELECT * FROM url WHERE short_code = ? AND expires_at > ?
                // 好处：不用手写 SQL。坏处：方法名太长，条件一多就难读。

                .map(url -> {
                    // 【访问统计】查到有效记录后，先把访问次数 +1 并写回数据库，再返回原始链接。
                    // 注意：这是"读-改-写"。单机低并发没问题；高并发下两个请求可能同时读到旧值，
                    // 后写的会覆盖先写的，导致丢计数。后面可以用原子 UPDATE 或 Redis 计数器优化。
                    long current = url.getAccessCount() == null ? 0L : url.getAccessCount();
                    url.setAccessCount(current + 1);
                    urlRepository.save(url);
                    return url.getOriginalUrl();
                });
                // 【取字段】查到了 Url 对象，先更新访问次数，再取出 originalUrl 返回。
                // 如果查不到，Optional 是空的，map 不会执行，直接返回空 Optional。
    }

    /**
     * 查询某个短码的访问次数。
     * 用 findByShortCode（不过滤过期时间），过期记录也能查到历史访问次数。
     */
    public Optional<Long> getAccessCount(String shortCode) {
        return urlRepository.findByShortCode(shortCode)
                .map(Url::getAccessCount);
    }

    /**
     * 十进制数字 → 62 进制字符串。
     * 这就是短链最核心的算法，本质和"十进制转二进制"完全相同，只是把基数换成了 62。
     */
    private String encodeBase62(Long number) {
        // 【入参】要转换的十进制数，例如 1762387200000

        if (number == 0) {
            // 【边界情况】0 转换后应该是 "0"，但下面 while 循环进不去（条件是 number > 0），所以单独处理。
            return String.valueOf(ALPHABET.charAt(0));
            // ALPHABET.charAt(0) 就是字符 '0'。
        }

        StringBuilder sb = new StringBuilder();
        // 【容器】StringBuilder 用来拼字符。
        // 为什么不用 String 直接 += ？因为 String 是不可变的，每次 += 都会创建新对象，循环里性能差。
        // StringBuilder 是可变字符序列，适合在循环里反复追加。

        while (number > 0) {
            // 【循环】只要数字还没除完，就继续取位。
            // 举例：把十进制的 125 转成 10 进制（也就是它本身）：
            //   125 % 10 = 5  → 取出最低位 5
            //   125 / 10 = 12 → 去掉最低位
            //   12 % 10 = 2   → 取出 2
            //   12 / 10 = 1
            //   1 % 10 = 1    → 取出 1
            //   1 / 10 = 0    → 结束
            //   取出的顺序是 5、2、1，所以要反转成 125
            // 换成 62 进制也是完全一样的逻辑，只是除数从 10 变成 62，字符从数字变成 ALPHABET 里的字符。

            sb.append(ALPHABET.charAt((int) (number % BASE)));
            // 【取当前位】number % 62 得到 0-61 的下标，用这个下标去 ALPHABET 里取字符。
            // 例如 number % 62 = 10 → ALPHABET.charAt(10) = 'a'。
            // (int) 是强制类型转换：number % BASE 的结果是 long，charAt 需要 int 下标。

            number = number / BASE;
            // 【去掉最低位】整除 62，相当于十进制里的"除以 10 去掉最后一位"。
        }

        return sb.reverse().toString();
        // 【反转】上面取出的是"从低位到高位"，所以要反转成正常顺序。
        // toString() 把 StringBuilder 转成普通 String 返回。
    }
}
