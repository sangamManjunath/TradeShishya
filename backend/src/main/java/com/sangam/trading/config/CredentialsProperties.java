package com.sangam.trading.config;

import com.sangam.trading.auth.Trading212Auth;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

@Component
public class CredentialsProperties {

    private static final Logger log = LoggerFactory.getLogger(CredentialsProperties.class);

    @Value("${app.credentials.file:../config/credentials.properties}")
    private String credentialsFilePath;

    private String apiKey = "";
    private String apiSecret = "";
    private String llmApiKey = "";
    private String mode = "demo";
    private boolean configured;

    @PostConstruct
    public void load() {
        Path path = resolveCredentialsPath();
        if (!Files.exists(path)) {
            log.warn("Credentials file not found at {}. Use the Setup screen or create config/credentials.properties.",
                    path);
            return;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            props.load(in);
            apiKey = props.getProperty("trading212.api.key", "").trim();
            apiSecret = props.getProperty("trading212.api.secret", "").trim();
            llmApiKey = props.getProperty("llm.nim.api_key", "").trim();
            mode = props.getProperty("trading212.mode", "demo").trim();
            configured = !Trading212Auth.isPlaceholder(apiKey) && !Trading212Auth.isPlaceholder(apiSecret);
            if (configured) {
                log.info("Trading 212 credentials loaded from {} (mode={})", path, mode);
            } else {
                log.warn("Credentials file exists but contains placeholders. Edit {} before trading.", path);
            }
            if (!llmApiKey.isBlank()) {
                log.info("LLM NIM API key loaded from {}", path);
            }
        } catch (IOException e) {
            log.error("Failed to load credentials from {}", path, e);
        }
    }

    public void reload() {
        load();
    }

    public void save(String key, String secret, String tradingMode, String llmKey) throws IOException {
        Path path = resolveCredentialsPath();
        Files.createDirectories(path.getParent());
        Properties props = new Properties();
        props.setProperty("trading212.api.key", key);
        props.setProperty("trading212.api.secret", secret);
        props.setProperty("trading212.mode", tradingMode != null ? tradingMode : "demo");
        if (llmKey != null && !llmKey.isBlank()) {
            props.setProperty("llm.nim.api_key", llmKey);
        }
        try (var out = Files.newOutputStream(path)) {
            props.store(out, "Shishya Trading AI - do not commit real credentials");
        }
        this.apiKey = key;
        this.apiSecret = secret;
        this.mode = tradingMode != null ? tradingMode : "demo";
        this.llmApiKey = llmKey != null ? llmKey : "";
        this.configured = !Trading212Auth.isPlaceholder(apiKey) && !Trading212Auth.isPlaceholder(apiSecret);
    }

    private Path resolveCredentialsPath() {
        Path path = Paths.get(credentialsFilePath);
        if (!path.isAbsolute()) {
            path = Paths.get(System.getProperty("user.dir")).resolve(path).normalize();
        }
        return path;
    }

    public Path getCredentialsPath() {
        return resolveCredentialsPath();
    }

    public String getApiKey() {
        return apiKey;
    }

    public String getApiSecret() {
        return apiSecret;
    }

    public String getMode() {
        return mode;
    }

    public boolean isConfigured() {
        return configured;
    }

    public String getLlmApiKey() {
        return llmApiKey;
    }

    public boolean isLlmConfigured() {
        return llmApiKey != null && !llmApiKey.isBlank();
    }

    public String getAuthHeader() {
        return Trading212Auth.getAuthHeader(apiKey, apiSecret);
    }
}
