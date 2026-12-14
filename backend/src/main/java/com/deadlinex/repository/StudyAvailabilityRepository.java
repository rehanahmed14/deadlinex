package com.deadlinex.repository;

import com.deadlinex.model.StudyAvailability;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Optional;

public interface StudyAvailabilityRepository extends JpaRepository<StudyAvailability, Long> {
    List<StudyAvailability> findByUserIdOrderByDayOfWeekAsc(Long userId);
    Optional<StudyAvailability> findByUserIdAndDayOfWeek(Long userId, DayOfWeek dayOfWeek);
}
