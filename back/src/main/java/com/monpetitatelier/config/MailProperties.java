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
    private boolean enabled = false;
    private String provider = "smtp"; // smtp | resend
    private String from;
    private String fromName;
    private String resendApiKey;
    private String resendBaseUrl = "https://api.resend.com";
}
