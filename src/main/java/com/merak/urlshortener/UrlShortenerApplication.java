// 【包声明】本文件属于 com.merak.urlshortener 这个包（包 = Java 里的文件夹路径）。
// Spring Boot 启动时默认只扫描"主类所在包及其所有子包"，所以下面所有 controller/service/model 都在它的扫描范围内。
package com.merak.urlshortener;

import org.springframework.boot.SpringApplication;                      // 【导入】SpringApplication：负责把整个应用启动起来（创建容器、启动内嵌 Tomcat）
import org.springframework.boot.autoconfigure.SpringBootApplication;   // 【导入】@SpringBootApplication 注解就定义在这个包里

/**
 * 主类（启动类）。
 * 一个 Spring Boot 项目有且只有一个带 @SpringBootApplication 的类，它是整个程序的入口。
 */
@SpringBootApplication
// 【注解】@SpringBootApplication 是三个注解的"三合一"：
//   1. @SpringBootConfiguration —— 标记这是一个配置类
//   2. @EnableAutoConfiguration —— 开启自动配置：看到 pom 里有 web 依赖就自动配 Tomcat，有 JPA 依赖就自动配数据源
//   3. @ComponentScan           —— 扫描本包及子包，把 @Controller / @Service / @Repository 标注的类都创建成 Bean
// 注意：删掉这个注解，项目就起不来，因为它不是"注释"，是让框架干活的开关。
public class UrlShortenerApplication {

    public static void main(String[] args) {
        // 【入口方法】JVM 启动时找的就是 public static void main(String[] args) 这个固定写法。
        //   public  —— 公开，JVM 能调用
        //   static  —— 静态，不用 new 对象就能调用
        //   void    —— 没有返回值
        //   String[] args —— 接收命令行参数，本例没用到

        SpringApplication.run(UrlShortenerApplication.class, args);
        // 【启动】把主类的 Class 对象交给 Spring：
        //   1. 创建 Spring 容器（IoC 容器）
        //   2. 扫描并实例化所有 Bean（Controller / Service / Repository）
        //   3. 启动内嵌 Tomcat，默认监听 8080 端口
        // 这一行执行完，控制台会打印 "Started UrlShortenerApplication in x.xx seconds"
    }

}
