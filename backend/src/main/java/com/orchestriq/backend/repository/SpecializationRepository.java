
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.Specialization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface SpecializationRepository
        extends JpaRepository<Specialization, UUID> {

    @Query("""
            SELECT CASE WHEN COUNT(s) > 0 THEN true ELSE false END
            FROM Specialization s
            WHERE LOWER(TRIM(s.specializationName)) =
                  LOWER(TRIM(:specializationName))
            """)
    boolean existsByNormalizedName(
            @Param("specializationName") String specializationName
    );

    List<Specialization> findAllByStatus(String status);

    List<Specialization> findAllBySpecializationNameContainingIgnoreCase(
            String keyword
    );
}
