package com.smashflow.backend.modules.court.model;

import com.smashflow.backend.modules.court.model.enums.CourtStatus;
import com.smashflow.backend.modules.court.model.enums.CourtType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "courts")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class Court {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(nullable = false, name = "court_type")
    @Enumerated(EnumType.STRING)
    CourtType courtType;

    @Column(name = "image_url")
    private String imageUrl;

    @Column
    private String description;

    @Column(nullable = true)
    @Enumerated(EnumType.STRING)
    CourtStatus status;

    @Column(name = "status_start_at")
    private LocalDateTime statusStartAt;

    @Column(name = "status_end_at")
    private LocalDateTime statusEndAt;

    @Column(name = "indefinite_closure", nullable = false)
    private boolean indefiniteClosure = false;

    @Column(name = "status_reason", length = 500)
    private String statusReason;



    public boolean isBlockedBetween(LocalDateTime start, LocalDateTime end) {
        if (status == null || status == CourtStatus.ACTIVE) {
            return false;
        }
        if (statusStartAt == null) {
            return true;
        }
        if (status == CourtStatus.CLOSED && indefiniteClosure) {
            return end.isAfter(statusStartAt);
        }
        if (statusEndAt == null) {
            return end.isAfter(statusStartAt);
        }
        // Hai khoảng [start, end) và [statusStartAt, statusEndAt) giao nhau
        return start.isBefore(statusEndAt) && end.isAfter(statusStartAt);
    }
}
