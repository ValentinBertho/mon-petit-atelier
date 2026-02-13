package com.monpetitatelier.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.mail")
@Getter
@Setter
public class MailProperties {
    private boolean enabled = false;  // Default to false (dev mode)
    private String from;
    private String fromName;
}
