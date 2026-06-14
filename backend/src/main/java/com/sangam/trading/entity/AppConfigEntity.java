package com.sangam.trading.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "app_config")
public class AppConfigEntity {

    @Id
    @Column(name = "config_key")
    private String key;

    @Column(length = 2000)
    private String value;

    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    public void touch() {
        updatedAt = Instant.now();
    }

    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }
    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
