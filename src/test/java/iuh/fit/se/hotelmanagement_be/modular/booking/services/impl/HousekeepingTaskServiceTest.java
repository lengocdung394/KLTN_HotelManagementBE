package iuh.fit.se.hotelmanagement_be.modular.booking.services.impl;

import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Account;
import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Employee;
import iuh.fit.se.hotelmanagement_be.modular.auth.repositories.AccountRepository;
import iuh.fit.se.hotelmanagement_be.modular.auth.repositories.EmployeeRepository;
import iuh.fit.se.hotelmanagement_be.modular.booking.entities.HousekeepingTask;
import iuh.fit.se.hotelmanagement_be.modular.booking.repositories.HousekeepingTaskRepository;
import iuh.fit.se.hotelmanagement_be.modular.branch.entities.Hotel;
import iuh.fit.se.hotelmanagement_be.modular.notification.services.NotificationService;
import iuh.fit.se.hotelmanagement_be.modular.room.entities.Room;
import iuh.fit.se.hotelmanagement_be.modular.room.repositories.RoomRepository;
import iuh.fit.se.hotelmanagement_be.modular.room.services.impl.RoomSocketEmitter;
import iuh.fit.se.hotelmanagement_be.modular.shift.entities.ShiftAssignment;
import iuh.fit.se.hotelmanagement_be.modular.shift.repositories.ShiftAssignmentRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HousekeepingTaskServiceTest {
    @Mock HousekeepingTaskRepository taskRepository;
    @Mock EmployeeRepository employeeRepository;
    @Mock AccountRepository accountRepository;
    @Mock RoomRepository roomRepository;
    @Mock RoomSocketEmitter roomSocketEmitter;
    @Mock NotificationService notificationService;
    @Mock ShiftAssignmentRepository shiftAssignmentRepository;
    @Mock BookingSocketEmitter bookingSocketEmitter;

    @InjectMocks HousekeepingTaskService housekeepingTaskService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void assignsCheckoutTaskToHousekeeperOnCurrentShiftEvenWhenCheckoutWasEarlier() {
        Long hotelId = 7L;
        LocalDateTime checkoutTime = LocalDateTime.of(2026, 12, 4, 12, 0);
        LocalDateTime now = LocalDateTime.now();
        LocalDate workDate = now.toLocalDate();
        LocalTime currentTime = now.toLocalTime();
        String shiftType;
        if (currentTime.isBefore(LocalTime.of(6, 0))) {
            workDate = workDate.minusDays(1);
            shiftType = "Ca đêm";
        } else if (currentTime.isBefore(LocalTime.of(14, 0))) {
            shiftType = "Ca sáng";
        } else if (currentTime.isBefore(LocalTime.of(22, 0))) {
            shiftType = "Ca chiều";
        } else {
            shiftType = "Ca đêm";
        }
        Hotel hotel = Hotel.builder().id(hotelId).build();
        Account managerAccount = Account.builder()
                .email("manager@example.com")
                .employee(Employee.builder().hotel(hotel).build())
                .build();
        Account housekeeperAccount = Account.builder().id("ACCOUNT-1").build();
        Employee housekeeper = Employee.builder()
                .id("EMP-1")
                .fullName("Housekeeper")
                .position("Buồng phòng")
                .hotel(hotel)
                .account(housekeeperAccount)
                .build();
        Room room = Room.builder().id("ROOM-1").roomNumber("101").build();
        HousekeepingTask task = new HousekeepingTask();
        task.setRoom(room);
        task.setHotelId(hotelId);
        task.setStatus("NEEDS_ASSIGNMENT");
        task.setCreatedAt(checkoutTime);
        ShiftAssignment laterShift = ShiftAssignment.builder()
                .employee(housekeeper)
                .workDate(workDate)
                .shiftType(shiftType)
                .shiftTime("14:00 – 22:00")
                .role("Buồng phòng")
                .status("SCHEDULED")
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(managerAccount, "password", List.of()));
        when(accountRepository.findByEmail("manager@example.com")).thenReturn(Optional.of(managerAccount));
        when(taskRepository.findById("TASK-1")).thenReturn(Optional.of(task));
        when(employeeRepository.findById("EMP-1")).thenReturn(Optional.of(housekeeper));
        when(shiftAssignmentRepository.findByHotelIdAndWorkDate(hotelId, workDate))
                .thenReturn(List.of(laterShift));

        assertEquals("EMP-1", housekeepingTaskService.assignTask("TASK-1", "EMP-1").assignedEmployeeId());
    }
}
