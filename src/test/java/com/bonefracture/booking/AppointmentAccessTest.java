package com.bonefracture.booking;

import com.bonefracture.persistence.UserEntity;
import com.bonefracture.persistence.UserRepository;
import com.bonefracture.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Who may do what with an appointment, with the exact error messages. Written before the Lab 11
 * refactoring of AppointmentBookingServiceImpl, to show that its behaviour did not change.
 */
@SpringBootTest
@Transactional
class AppointmentAccessTest {

    private static final String ONLY_DOCTOR = "Only the doctor of this appointment can do this";
    private static final String OTHER_USERS = "This appointment belongs to other users";

    @Autowired
    private AppointmentBookingService bookingService;

    @Autowired
    private UserRepository userRepository;

    private Long doctor;
    private Long patient;
    private Long stranger;
    private Long appointment;

    @BeforeEach
    void setUp() {
        doctor = save("smith@clinic.com", Role.DOCTOR);
        patient = save("john@mail.com", Role.PATIENT);
        stranger = save("brown@clinic.com", Role.DOCTOR);
        appointment = bookingService.request(patient, doctor, LocalDateTime.now().plusDays(3)).getId();
    }

    private Long save(String email, Role role) {
        return userRepository.save(new UserEntity("Name", email, "hash", role)).getId();
    }

    private static void assertRefused(String message, Runnable action) {
        assertEquals(message, assertThrows(NotAllowedException.class, action::run).getMessage());
    }

    @Test
    void onlyTheDoctorConfirmsAndSendsReminders() {
        assertRefused(ONLY_DOCTOR, () -> bookingService.confirm(appointment, patient));
        assertRefused(ONLY_DOCTOR, () -> bookingService.confirm(appointment, stranger));
        assertDoesNotThrow(() -> bookingService.confirm(appointment, doctor));

        assertRefused(ONLY_DOCTOR, () -> bookingService.sendReminder(appointment, patient));
        assertRefused(ONLY_DOCTOR, () -> bookingService.sendReminder(appointment, stranger));
        assertDoesNotThrow(() -> bookingService.sendReminder(appointment, doctor));
    }

    @Test
    void onlyTheTwoParticipantsReadAndCancel() {
        assertEquals(appointment, bookingService.get(appointment, doctor).getId());
        assertEquals(appointment, bookingService.get(appointment, patient).getId());
        assertRefused(OTHER_USERS, () -> bookingService.get(appointment, stranger));

        assertRefused(OTHER_USERS, () -> bookingService.cancel(appointment, stranger));
        assertDoesNotThrow(() -> bookingService.cancel(appointment, patient));
    }

    @Test
    void aMissingAppointmentIsReportedBeforeTheAccessCheck() {
        long missing = 999_999L;

        assertThrows(AppointmentNotFoundException.class, () -> bookingService.get(missing, stranger));
        assertThrows(AppointmentNotFoundException.class, () -> bookingService.confirm(missing, stranger));
        assertThrows(AppointmentNotFoundException.class, () -> bookingService.cancel(missing, stranger));
        assertThrows(AppointmentNotFoundException.class, () -> bookingService.sendReminder(missing, stranger));
    }
}
