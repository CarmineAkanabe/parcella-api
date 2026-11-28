package com.carmineabk.parcella.service;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
public class GeoService {

    // ST_MakePoint takes (x, y) = (longitude, latitude). The order is the classic trap.
    private static final String DISTANCE_SQL = """
            SELECT ST_Distance(
                CAST(ST_SetSRID(ST_MakePoint(:lng1, :lat1), 4326) AS geography),
                CAST(ST_SetSRID(ST_MakePoint(:lng2, :lat2), 4326) AS geography))
            """;

    private final JdbcClient jdbc;

    public GeoService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Straight-line distance over the WGS84 spheroid, rounded to whole meters. */
    public long distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        Double meters = jdbc.sql(DISTANCE_SQL)
                .param("lat1", lat1)
                .param("lng1", lng1)
                .param("lat2", lat2)
                .param("lng2", lng2)
                .query(Double.class)
                .single();
        return Math.round(meters);
    }

    public long distanceMeters(GeoPoint from, GeoPoint to) {
       return distanceMeters(from.lat(), from.lng(), to.lat(), to.lng());
    }
}