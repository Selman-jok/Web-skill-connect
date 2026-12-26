package com.skillconnect.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "worker_profiles")
public class WorkerProfile {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(nullable = false)
    private int experience;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private List<String> skills;

    @Column(nullable = false, columnDefinition = "text")
    private String bio;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal rate = BigDecimal.ZERO;

    @Column(nullable = false, columnDefinition = "text")
    private String availability = "available";

    @Column(nullable = false, columnDefinition = "text")
    private String verification = "not_submitted";

    @Column(name = "notify_requests", nullable = false)
    private boolean notifyRequests = true;

    @Column(name = "notify_messages", nullable = false)
    private boolean notifyMessages = true;

    @Column(name = "service_latitude", precision = 4, scale = 2)
    private BigDecimal serviceLatitude;

    @Column(name = "service_longitude", precision = 5, scale = 2)
    private BigDecimal serviceLongitude;

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public UUID getCategoryId() { return categoryId; }
    public void setCategoryId(UUID categoryId) { this.categoryId = categoryId; }
    public int getExperience() { return experience; }
    public void setExperience(int experience) { this.experience = experience; }
    public List<String> getSkills() { return skills; }
    public void setSkills(List<String> skills) { this.skills = skills; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public BigDecimal getRate() { return rate; }
    public void setRate(BigDecimal rate) { this.rate = rate; }
    public String getAvailability() { return availability; }
    public void setAvailability(String availability) { this.availability = availability; }
    public String getVerification() { return verification; }
    public void setVerification(String verification) { this.verification = verification; }
    public boolean isNotifyRequests() { return notifyRequests; }
    public void setNotifyRequests(boolean notifyRequests) { this.notifyRequests = notifyRequests; }
    public boolean isNotifyMessages() { return notifyMessages; }
    public void setNotifyMessages(boolean notifyMessages) { this.notifyMessages = notifyMessages; }
    public BigDecimal getServiceLatitude() { return serviceLatitude; }
    public void setServiceLatitude(BigDecimal serviceLatitude) { this.serviceLatitude = serviceLatitude; }
    public BigDecimal getServiceLongitude() { return serviceLongitude; }
    public void setServiceLongitude(BigDecimal serviceLongitude) { this.serviceLongitude = serviceLongitude; }
}
