
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.DoctorSchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DoctorScheduleRepository
        extends JpaRepository<DoctorSchedule, UUID> {

    List<DoctorSchedule> findAllByDoctorId(UUID doctorId);

    List<DoctorSchedule> findAllByFacilityId(UUID facilityId);

    List<DoctorSchedule> findAllByDoctorIdAndFacilityId(
            UUID doctorId,
            UUID facilityId
    );

    List<DoctorSchedule> findAllByDoctorIdAndStatus(
            UUID doctorId,
            String status
    );

    List<DoctorSchedule> findAllByFacilityIdAndStatus(
            UUID facilityId,
            String status
    );

    List<DoctorSchedule> findAllByDoctorIdAndFacilityIdAndStatus(
            UUID doctorId,
            UUID facilityId,
            String status
    );

    Optional<DoctorSchedule> findByScheduleIdAndDoctorId(
            UUID scheduleId,
            UUID doctorId
    );
}
