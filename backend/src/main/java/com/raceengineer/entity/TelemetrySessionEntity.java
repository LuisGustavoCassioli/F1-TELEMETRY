package com.raceengineer.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "telemetry_sessions")
public class TelemetrySessionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String sessionUid;

    @Column(nullable = false)
    private int packetFormat;

    @Column(nullable = false)
    private int gameYear;

    @Column(nullable = false)
    private String gameVersion;

    private String trackName;

    private String sessionTypeName;

    private String weatherName;

    private Long bestLapTimeMs;

    private long totalPacketsReceived;

    @Column(nullable = false)
    private Instant startedAt;

    @Column(nullable = false)
    private Instant lastPacketAt;

    public TelemetrySessionEntity() {
    }

    public TelemetrySessionEntity(String sessionUid, int packetFormat, int gameYear, String gameVersion) {
        this.sessionUid = sessionUid;
        this.packetFormat = packetFormat;
        this.gameYear = gameYear;
        this.gameVersion = gameVersion;
        this.startedAt = Instant.now();
        this.lastPacketAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getSessionUid() {
        return sessionUid;
    }

    public void setSessionUid(String sessionUid) {
        this.sessionUid = sessionUid;
    }

    public int getPacketFormat() {
        return packetFormat;
    }

    public void setPacketFormat(int packetFormat) {
        this.packetFormat = packetFormat;
    }

    public int getGameYear() {
        return gameYear;
    }

    public void setGameYear(int gameYear) {
        this.gameYear = gameYear;
    }

    public String getGameVersion() {
        return gameVersion;
    }

    public void setGameVersion(String gameVersion) {
        this.gameVersion = gameVersion;
    }

    public String getTrackName() {
        return trackName;
    }

    public void setTrackName(String trackName) {
        this.trackName = trackName;
    }

    public String getSessionTypeName() {
        return sessionTypeName;
    }

    public void setSessionTypeName(String sessionTypeName) {
        this.sessionTypeName = sessionTypeName;
    }

    public String getWeatherName() {
        return weatherName;
    }

    public void setWeatherName(String weatherName) {
        this.weatherName = weatherName;
    }

    public Long getBestLapTimeMs() {
        return bestLapTimeMs;
    }

    public void setBestLapTimeMs(Long bestLapTimeMs) {
        this.bestLapTimeMs = bestLapTimeMs;
    }

    public long getTotalPacketsReceived() {
        return totalPacketsReceived;
    }

    public void setTotalPacketsReceived(long totalPacketsReceived) {
        this.totalPacketsReceived = totalPacketsReceived;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getLastPacketAt() {
        return lastPacketAt;
    }

    public void setLastPacketAt(Instant lastPacketAt) {
        this.lastPacketAt = lastPacketAt;
    }
}
