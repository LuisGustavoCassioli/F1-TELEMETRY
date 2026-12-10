package com.raceengineer.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "udp_configurations")
public class UdpConfigurationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String bindAddress;

    @Column(nullable = false)
    private int port;

    @Column(nullable = false)
    private int expectedFormat;

    @Column(nullable = false)
    private int sendRateHz;

    @Column(nullable = false)
    private Instant updatedAt;

    public UdpConfigurationEntity() {
    }

    public UdpConfigurationEntity(String bindAddress, int port, int expectedFormat, int sendRateHz) {
        this.bindAddress = bindAddress;
        this.port = port;
        this.expectedFormat = expectedFormat;
        this.sendRateHz = sendRateHz;
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getBindAddress() {
        return bindAddress;
    }

    public void setBindAddress(String bindAddress) {
        this.bindAddress = bindAddress;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public int getExpectedFormat() {
        return expectedFormat;
    }

    public void setExpectedFormat(int expectedFormat) {
        this.expectedFormat = expectedFormat;
    }

    public int getSendRateHz() {
        return sendRateHz;
    }

    public void setSendRateHz(int sendRateHz) {
        this.sendRateHz = sendRateHz;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
