package com.luoter.clipurl.controller;

import com.luoter.clipurl.service.UrlService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 短链的 Web 入口：只负责接收请求、调用 Service、返回视图或跳转，不承载业务逻辑。
 */
@Controller
public class UrlController {

    private final UrlService urlService;

    /** 构造器注入，依赖不可变，也便于测试时直接传入 mock。 */
    public UrlController(UrlService urlService) {
        this.urlService = urlService;
    }

    /** 首页，返回视图 templates/index.html。 */
    @GetMapping("/")
    public String index() {
        return "index";
    }

    /**
     * 生成短链，并回显到首页。
     *
     * @param url 表单字段 name="url"，由 @RequestParam 直接绑定
     */
    @PostMapping("/shorten")
    public String shortenUrl(@RequestParam String url, Model model, HttpServletRequest request) {
        String shortCode = urlService.shortenUrl(url);

        // 域名和端口从请求中动态获取，避免部署环境变化后写死的地址失效
        String serverUrl = request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort();
        String shortUrl = serverUrl + "/" + shortCode;

        model.addAttribute("shortUrl", shortUrl);
        // 页面用它拼出 /stats/{shortCode} 统计链接
        model.addAttribute("shortCode", shortCode);

        return "index";
    }

    /**
     * 短码跳转到原始链接。
     */
    @GetMapping("/{shortCode}")
    public String redirectToOriginalUrl(@PathVariable String shortCode) {
        return urlService.getOriginalUrl(shortCode)
                // redirect: 前缀触发 302。必须用 302 而非 301：301 会被浏览器缓存，
                // 后续访问不再回源，访问统计失效且短链无法更改
                .map(url -> "redirect:" + url.trim())
                // 过期与不存在不做区分，统一回首页
                .orElse("redirect:/");
    }

    /**
     * 查询短码的访问次数，以纯文本返回，便于浏览器直接访问。
     */
    @GetMapping("/stats/{shortCode}")
    @ResponseBody
    public String stats(@PathVariable String shortCode) {
        return urlService.getAccessCount(shortCode)
                .map(count -> "短码 " + shortCode + " 的访问次数：" + count)
                .orElse("短码不存在：" + shortCode);
    }

}
