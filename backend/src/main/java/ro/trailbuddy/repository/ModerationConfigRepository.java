package ro.trailbuddy.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.trailbuddy.entity.ModerationConfig;

public interface ModerationConfigRepository extends JpaRepository<ModerationConfig, Short> {}
