package ro.trailbuddy.entity;

/** Named point along a trail; {@code elevationM} may be unknown. */
public record Waypoint(String name, double lat, double lng, Double elevationM) {}
