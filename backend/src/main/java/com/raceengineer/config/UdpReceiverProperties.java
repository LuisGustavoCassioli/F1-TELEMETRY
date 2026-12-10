package com.raceengineer.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "race-engineer.udp")
public class UdpReceiverProperties {

    private String bindAddress = "0.0.0.0";
    private int port = 20777;
    private int expectedFormat = 2025;
    private int sendRateHz = 60;
    private boolean autoStart = true;
    private long connectionTimeoutMs = 3000;
    private int maxPacketSize = 2048;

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

    public boolean isAutoStart() {
        return autoStart;
    }

    public void setAutoStart(boolean autoStart) {
        this.autoStart = autoStart;
    }

    public long getConnectionTimeoutMs() {
        return connectionTimeoutMs;
    }

    public void setConnectionTimeoutMs(long connectionTimeoutMs) {
        this.connectionTimeoutMs = connectionTimeoutMs;
    }

    public int getMaxPacketSize() {
        return maxPacketSize;
    }

    public void setMaxPacketSize(int maxPacketSize) {
        this.maxPacketSize = maxPacketSize;
    }
}
