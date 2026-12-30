package ro.trailbuddy.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.trailbuddy.entity.Region;

import java.time.Instant;
import java.util.List;

public interface RegionRepository extends JpaRepository<Region, Long> {
    List<Region> findAllByOrderByName();

    boolean existsByNameIgnoreCase(String name);

    @Query("""
            select r.id from Region r
            where not exists (select 1 from RegionWeatherStatus w where w.regionId = r.id and w.lastUpdated > :since)
            """)
    List<Long> findIdsWithWeatherOlderThan(Instant since);
}
