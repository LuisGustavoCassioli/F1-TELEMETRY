package com.raceengineer.repository;

import com.raceengineer.entity.TelemetrySessionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TelemetrySessionRepository extends JpaRepository<TelemetrySessionEntity, Long> {
    Optional<TelemetrySessionEntity> findBySessionUid(String sessionUid);
    List<TelemetrySessionEntity> findAllByOrderByLastPacketAtDesc();
}
