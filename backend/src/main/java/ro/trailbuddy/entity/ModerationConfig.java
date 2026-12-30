package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Single row (id 1), created by the migration. */
@Entity
@Table(name = "moderation_config")
@Getter
@Setter
public class ModerationConfig {
    public static final short ID = 1;
    @Id
    private Short id;
    private int maxRestrictionDays;
    private int maxBanDays;
}
