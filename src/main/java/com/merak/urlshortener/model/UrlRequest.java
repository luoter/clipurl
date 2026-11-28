package com.merak.urlshortener.model;   // 【包声明】model 层：数据模型

/**
 * 请求模型。
 * 原本的设想：如果接口用 @RequestBody 接收 JSON（{"url": "..."}），就需要这个类来接。
 * 但实际代码用的是 @RequestParam（表单提交），所以这个类在项目里没有被使用。
 * 属于"预留但没用上"的代码——面试官看到可能会问一句"这个类是干嘛的"。
 */
public class UrlRequest {

    private String url;
    // 【字段】要缩短的长链接。

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }
}
