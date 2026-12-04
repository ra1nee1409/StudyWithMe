package com.studywithme.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.TimeUnit;

@Configuration
public class MvcConfig implements WebMvcConfigurer {

    @Value("${app.upload.dir:uploads}")
    private String uploadDirPath;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path uploadDir = Paths.get(uploadDirPath).toAbsolutePath().normalize();

        // Chỉ mở tài nguyên tĩnh cho ảnh công khai; /uploads/cv/** được phục vụ qua controller kiểm tra chủ sở hữu
        for (String publicFolder : new String[]{"banners", "avatars", "courses"}) {
            Path folderPath = uploadDir.resolve(publicFolder).normalize();
            registry.addResourceHandler("/uploads/" + publicFolder + "/**")
                    .addResourceLocations(folderPath.toUri().toString())
                    .setCacheControl(CacheControl.maxAge(30, TimeUnit.DAYS).cachePublic());
        }
    }
}
