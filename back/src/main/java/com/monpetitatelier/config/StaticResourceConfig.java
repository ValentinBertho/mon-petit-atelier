package com.monpetitatelier.config;

import com.monpetitatelier.util.ImageFormat;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Configuration
public class StaticResourceConfig implements WebMvcConfigurer {

    // Files stored before uploads were named after their content may carry any extension
    // (.html, .svg…). Only images are served back, so none of them can open as a web page.
    // ".jpeg" is kept for files stored under their original name.
    static final Set<String> SERVED_EXTENSIONS = Stream.concat(
                    Arrays.stream(ImageFormat.values()).map(ImageFormat::extension),
                    Stream.of(".jpeg"))
            .collect(Collectors.toUnmodifiableSet());

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:" + uploadDir + "/")
                .resourceChain(false)
                .addResolver(new ImagesOnlyResolver());
    }

    static boolean isServedImage(String path) {
        int dot = path.lastIndexOf('.');
        return dot >= 0 && SERVED_EXTENSIONS.contains(path.substring(dot).toLowerCase(Locale.ROOT));
    }

    private static class ImagesOnlyResolver extends PathResourceResolver {
        @Override
        protected Resource getResource(@NonNull String resourcePath, @NonNull Resource location) throws IOException {
            return isServedImage(resourcePath) ? super.getResource(resourcePath, location) : null;
        }
    }
}
