package ro.trailbuddy.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.trailbuddy.entity.RegionWeatherStatus;

public interface RegionWeatherStatusRepository extends JpaRepository<RegionWeatherStatus, Long> {}
