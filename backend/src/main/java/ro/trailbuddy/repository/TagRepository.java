package ro.trailbuddy.repository;

import org.springframework.data.jpa.repository.*;
import ro.trailbuddy.entity.Tag;

import java.util.Collection;
import java.util.List;

public interface TagRepository extends JpaRepository<Tag, Long> {
    @Modifying
    @Query(value = "insert into tags (name) values (:name) on conflict (name) do nothing", nativeQuery = true)
    void ensure(String name);

    List<Tag> findByNameIn(Collection<String> names);
}
