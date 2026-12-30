package ro.trailbuddy.repository;

/** Projection for grouped counts. */
public interface CountById {
    Long getId();

    long getTotal();
}
