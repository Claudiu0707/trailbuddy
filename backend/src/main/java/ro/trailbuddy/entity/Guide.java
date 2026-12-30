package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;

/** Reference content maintained through migrations, hence read-only here. */
@Entity
@Table(name = "guides")
@Getter
public class Guide {
    @Id
    private Long id;
    private String slug;
    private String category;
    private String title;
    private String summary;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "steps_json")
    private List<String> steps;
    private int position;
}
