package com.bonefracture.persistence;

import com.bonefracture.practice.PracticeAttempt;
import com.bonefracture.practice.Verdict;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.awt.Rectangle;
import java.time.LocalDateTime;

/**
 * Database table for the practice answers of the students.
 */
@Entity
@Table(name = "practice_attempts")
public class PracticeAttemptEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "student_id")
    private UserEntity student;

    @Column(nullable = false)
    private String caseId;

    /** The student's box; all four are null when the answer was "no fracture". */
    private Integer boxX;
    private Integer boxY;
    private Integer boxWidth;
    private Integer boxHeight;

    @Column(nullable = false)
    private float overlap;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Verdict verdict;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected PracticeAttemptEntity() {
        // required by JPA
    }

    public PracticeAttemptEntity(UserEntity student, PracticeAttempt attempt) {
        this.student = student;
        this.caseId = attempt.getPracticeCase().id();
        this.overlap = attempt.getOverlap();
        this.verdict = attempt.getVerdict();
        this.createdAt = attempt.getDate();
        Rectangle mark = attempt.getStudentMark();
        if (mark != null) {
            this.boxX = mark.x;
            this.boxY = mark.y;
            this.boxWidth = mark.width;
            this.boxHeight = mark.height;
        }
    }

    public Long getId() {
        return id;
    }

    public UserEntity getStudent() {
        return student;
    }

    public String getCaseId() {
        return caseId;
    }

    /** null when the answer was "no fracture". */
    public Rectangle getStudentMark() {
        return boxX == null ? null : new Rectangle(boxX, boxY, boxWidth, boxHeight);
    }

    public float getOverlap() {
        return overlap;
    }

    public Verdict getVerdict() {
        return verdict;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
