package ro.trailbuddy.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import ro.trailbuddy.service.StorageService;

import java.time.Duration;

@Configuration
@RequiredArgsConstructor
class WebConfig implements WebMvcConfigurer {
    private final StorageService storage;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:" + storage.root() + "/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(30)));
    }
}
