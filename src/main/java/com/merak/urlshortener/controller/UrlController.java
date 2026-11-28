package com.merak.urlshortener.controller;   // 【包声明】controller 层：负责接收 HTTP 请求、调用 Service、返回结果

import com.merak.urlshortener.service.UrlService;   // 【导入】Service 层：真正干活的类（生成短码、查原始链接）
import com.merak.urlshortener.model.UrlRequest;    // 【导入】请求体模型（注：本类实际没用到，属于多余导入）
import org.springframework.beans.factory.annotation.Autowired;   // 【导入】@Autowired（注：本类也没用到，因为改用构造器注入了）
import org.springframework.http.HttpStatus;          // 【导入】HTTP 状态码常量（注：本类没用到）
import org.springframework.http.ResponseEntity;     // 【导入】带状态码的响应对象（注：本类没用到）
import org.springframework.stereotype.Controller;   // 【导入】@Controller 注解
import org.springframework.ui.Model;                 // 【导入】Model：往页面里塞数据的容器
import org.springframework.web.bind.annotation.*;   // 【导入】@GetMapping / @PostMapping / @RequestParam / @PathVariable 等都在这个包里
import jakarta.servlet.http.HttpServletRequest;     // 【导入】HttpServletRequest：代表一次 HTTP 请求，能拿到协议、主机、端口

import java.net.URI;   // 【导入】URI 工具类（注：本类没用到）

/**
 * 控制器层。
 * 职责非常单一：收请求 → 调 Service → 返回结果。业务逻辑一行都不写在这里。
 */
@Controller
// 【注解】@Controller 告诉 Spring："这是一个处理 Web 请求的类，请创建它并交给你管理"。
// 注意它不是"注释"——删掉它，这个类就不会被 Spring 识别，所有路由失效，访问会 404。
// 区别：@Controller 返回"页面名"（由 Thymeleaf 渲染）；@RestController 返回 JSON 字符串。
public class UrlController {

    private final UrlService urlService;
    // 【字段】Service 的引用。
    // final 表示"初始化之后不能再改"，保证这个依赖不会被中途换掉。

    public UrlController(UrlService urlService) {
        // 【构造器注入】Spring 创建 UrlController 时，会自动从容器里找到 UrlService 的实例，通过这个构造器传进来。
        // 这是 Spring 官方推荐的写法，比在字段上写 @Autowired 更好：
        //   1. 字段可以 final，依赖不可变
        //   2. 单元测试时可以直接 new UrlController(mockService)，不用启动 Spring
        //   3. 如果两个类互相依赖，启动时就会报错，而不是运行到一半才炸
        this.urlService = urlService;
    }

    @GetMapping("/")
    // 【路由】当浏览器用 GET 请求访问 "/"（根路径）时，调用下面这个方法。
    // GET 是浏览器地址栏直接回车时用的方法。
    public String index() {
        // 【方法】返回首页。
        // 返回值 "index" 不是字符串内容，而是"视图名"：
        // Spring + Thymeleaf 会去找 src/main/resources/templates/index.html，把页面渲染出来。
        return "index";
    }

    /**
     * 处理"生成短链接"的请求。
     * 浏览器提交表单（method="post"）时会走到这里。
     */
    @PostMapping("/shorten")
    // 【路由】POST 请求访问 /shorten 时调用。POST 一般是表单提交，参数放在请求体里。
    public String shortenUrl(@RequestParam String url, Model model, HttpServletRequest request) {
        // 【参数1】@RequestParam String url：从请求参数里取出名为 "url" 的值。
        //          表单里 <input name="url"> 提交上来的长链接，就通过这个注解自动注入。
        // 【参数2】Model model：一个"往页面传数据"的篮子，往里放的东西可以在 index.html 里取出来显示。
        // 【参数3】HttpServletRequest request：代表这次请求本身，用来拼出完整的短链地址。

        String shortCode = urlService.shortenUrl(url);
        // 【调用 Service】生成短码。比如传入 https://www.baidu.com，返回 "1aB3xK"。
        // Controller 不关心怎么生成的，只负责把活派出去（这叫"分层"）。

        String serverUrl = request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort();
        // 【拼服务器地址】把当前请求的协议、主机名、端口拼起来。
        //   request.getScheme()     → "http"（如果上了 HTTPS 就是 "https"）
        //   request.getServerName() → "localhost"（部署到服务器后就是域名或 IP）
        //   request.getServerPort() → 8080
        // 拼完得到 http://localhost:8080
        // 为什么不写死？因为部署到线上后地址会变，从请求里动态取才通用。

        String shortUrl = serverUrl + "/" + shortCode;
        // 【拼短链】http://localhost:8080 + "/" + 1aB3xK  →  http://localhost:8080/1aB3xK

        model.addAttribute("shortUrl", shortUrl);
        // 【塞数据】把短链放进 Model，key 叫 "shortUrl"。
        // index.html 里 th:if="${shortUrl}" 就是判断这个 key 有没有值。

        model.addAttribute("shortCode", shortCode);
        // 【塞数据】把短码也放进 Model，页面上的"访问统计"链接要用它拼 /stats/{shortCode}。

        return "index";
        // 【返回视图】重新渲染 index 页面，这时页面上会多出"您的短链接：http://localhost:8080/1aB3xK"
    }

    /**
     * 处理"访问短链接"的请求。
     * 浏览器访问 http://localhost:8080/1aB3xK 时，1aB3xK 就是 shortCode。
     */
    @GetMapping("/{shortCode}")
    // 【路由】{shortCode} 是"路径变量"，URL 里这一段的实际内容会被赋给方法参数。
    // 注意：这个映射能匹配任意一级路径，所以 "/" 那个更具体的映射会优先匹配。
    public String redirectToOriginalUrl(@PathVariable String shortCode) {
        // 【参数】@PathVariable 表示"从 URL 路径里取值"。
        // 访问 /1aB3xK 时，shortCode = "1aB3xK"。
        // 对比：@RequestParam 取的是 ?url=xxx 这种查询参数，@PathVariable 取的是路径本身的一段。

        return urlService.getOriginalUrl(shortCode)
                // 【查库】Service 返回 Optional<String>：有值代表找到，空代表没找到或已过期。

                .map(url -> "redirect:" + url.trim())
                // 【找到时】Optional.map：如果有值，就把原始链接加工成 "redirect:https://www.baidu.com"。
                // "redirect:" 是 Spring MVC 的特殊前缀，看到它就会返回 302 状态码 + Location 响应头。
                // 为什么用 302 不用 301？301 是永久重定向，浏览器会缓存，第二次访问根本不经过服务器，
                // 访问量就统计不到了，短链也无法修改。302 是临时重定向，每次都会请求服务器。
                // url.trim() 是为了去掉用户输入时可能带的前后空格。

                .orElse("redirect:/");
                // 【没找到时】Optional.orElse：给一个兜底值，跳回首页。
                // 注意：这里"过期"和"不存在"的处理是一样的，都跳首页，用户看不出区别。
    }

    /**
     * 查询某个短码的访问次数。
     * 返回纯文本，浏览器直接访问 http://localhost:8080/stats/短码 就能看到。
     * @ResponseBody 表示"把返回值直接写进响应体"，不经过 Thymeleaf 模板。
     */
    @GetMapping("/stats/{shortCode}")
    @ResponseBody
    public String stats(@PathVariable String shortCode) {
        return urlService.getAccessCount(shortCode)
                .map(count -> "短码 " + shortCode + " 的访问次数：" + count)
                .orElse("短码不存在：" + shortCode);
    }

}
