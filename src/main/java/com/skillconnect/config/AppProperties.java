package com.skillconnect.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "skillconnect")
public class AppProperties {
    private String appOrigin = "http://localhost:8080";
    private boolean enableDemoLogin = true;
    private boolean autoSeedDemo = true;
    private String demoPassword = "SkillConnectDemo2026!";
    private String mailFrom = "";

    public String getAppOrigin() {
        return appOrigin;
    }

    public void setAppOrigin(String appOrigin) {
        this.appOrigin = appOrigin;
    }

    public boolean isEnableDemoLogin() {
        return enableDemoLogin;
    }

    public void setEnableDemoLogin(boolean enableDemoLogin) {
        this.enableDemoLogin = enableDemoLogin;
    }

    public boolean isAutoSeedDemo() {
        return autoSeedDemo;
    }

    public void setAutoSeedDemo(boolean autoSeedDemo) {
        this.autoSeedDemo = autoSeedDemo;
    }

    public String getDemoPassword() {
        return demoPassword;
    }

    public void setDemoPassword(String demoPassword) {
        this.demoPassword = demoPassword;
    }

    public String getMailFrom() {
        return mailFrom;
    }

    public void setMailFrom(String mailFrom) {
        this.mailFrom = mailFrom;
    }
}
