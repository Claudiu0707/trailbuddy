package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;

@Entity
@Table(name = "tags")
@Getter
public class Tag {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
}
