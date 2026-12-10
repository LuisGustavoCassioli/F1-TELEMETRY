package com.raceengineer.repository;

import com.raceengineer.entity.UdpConfigurationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UdpConfigurationRepository extends JpaRepository<UdpConfigurationEntity, Long> {
    Optional<UdpConfigurationEntity> findTopByOrderByIdDesc();
}
