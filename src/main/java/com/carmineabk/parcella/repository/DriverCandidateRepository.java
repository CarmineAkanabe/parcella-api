package com.carmineabk.parcella.repository;

import com.carmineabk.parcella.domain.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.UUID;

public interface DriverCandidateRepository extends Repository<User, UUID> {

    // ST_MakePoint takes (longitude, latitude). The point is built in SQL, so no JTS binding is involved.
    String SELECT = """
            SELECT u.id AS "driverId", u.full_name AS "fullName", u.avatar_image AS "avatarImage",
                   u.average_rating AS "averageRating", u.trust_score AS "trustScore",
                   v.type AS "vehicleType",
                   ROUND(ST_Distance(l.point,
                         CAST(ST_SetSRID(ST_MakePoint(:lng, :lat), 4326) AS geography))) AS "distanceMeters"
            """;

    String FROM_AND_WHERE = """
            FROM users u
            JOIN locations l ON l.id = u.registered_location_id
            JOIN vehicles v ON v.driver_id = u.id AND v.active = TRUE
            WHERE u.role = 'DRIVER'
              AND u.verification_status = 'APPROVED'
              AND u.availability_status = 'AVAILABLE'
              AND v.max_package_size IN (:sizes)
              AND ST_DWithin(l.point,
                             CAST(ST_SetSRID(ST_MakePoint(:lng, :lat), 4326) AS geography),
                             :radius)
            """;

    String COUNT = "SELECT COUNT(*) " + FROM_AND_WHERE;

    // Fixed ORDER BY strings: user input never reaches SQL. u.id is the final tie-breaker so paging is stable.
    String BY_DISTANCE = "ORDER BY \"distanceMeters\" ASC, u.average_rating DESC, u.id";
    String BY_RATING = "ORDER BY u.average_rating DESC, u.trust_score DESC, \"distanceMeters\" ASC, u.id";
    String BY_TRUST = "ORDER BY u.trust_score DESC, u.average_rating DESC, \"distanceMeters\" ASC, u.id";

    /** sizes = vehicle sizes allowed to carry the package (never empty: the caller guards that). Pageable must be unsorted. */
    @Query(value = SELECT + FROM_AND_WHERE + BY_DISTANCE, countQuery = COUNT, nativeQuery = true)
    Page<DriverCandidate> findByDistance(@Param("lat") double lat, @Param("lng") double lng,
                                         @Param("sizes") Collection<String> sizes,
                                         @Param("radius") double radius, Pageable pageable);

    @Query(value = SELECT + FROM_AND_WHERE + BY_RATING, countQuery = COUNT, nativeQuery = true)
    Page<DriverCandidate> findByRating(@Param("lat") double lat, @Param("lng") double lng,
                                       @Param("sizes") Collection<String> sizes,
                                       @Param("radius") double radius, Pageable pageable);

    @Query(value = SELECT + FROM_AND_WHERE + BY_TRUST, countQuery = COUNT, nativeQuery = true)
    Page<DriverCandidate> findByTrust(@Param("lat") double lat, @Param("lng") double lng,
                                      @Param("sizes") Collection<String> sizes,
                                      @Param("radius") double radius, Pageable pageable);
}