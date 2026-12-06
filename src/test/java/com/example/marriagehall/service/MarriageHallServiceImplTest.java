package com.example.marriagehall.service;

import com.example.marriagehall.dto.HallBookingDTO;
import com.example.marriagehall.entity.MarriageHallBooking;
import com.example.marriagehall.exception.DoubleBookingException;
import com.example.marriagehall.exception.InvalidBookingException;
import com.example.marriagehall.repository.MarriageHallRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MarriageHallServiceImplTest {

    @Mock
    private MarriageHallRepository repository;

    @InjectMocks
    private MarriageHallServiceImpl service;

    private HallBookingDTO validDto() {
        HallBookingDTO dto = new HallBookingDTO();
        dto.setCustomerName("Ananya Shetty");
        dto.setHallName("Royal Palace");
        dto.setEventDate(LocalDate.now().plusDays(30));
        dto.setHallCapacity(300);
        dto.setRentAmount(new BigDecimal("75000.00"));
        dto.setBookingStatus("confirmed");
        return dto;
    }

    @Test
    void rejectsDoubleBooking() {
        HallBookingDTO dto = validDto();
        when(repository.countActiveBookings(eq("Royal Palace"), any(LocalDate.class))).thenReturn(1L);

        DoubleBookingException ex = assertThrows(DoubleBookingException.class, () -> service.addBooking(dto));

        assertEquals("This hall is already booked for the selected date.", ex.getMessage());
        verify(repository, never()).save(any());
    }

    @Test
    void savesWhenHallIsFree() {
        HallBookingDTO dto = validDto();
        when(repository.countActiveBookings(eq("Royal Palace"), any(LocalDate.class))).thenReturn(0L);
        when(repository.save(any(MarriageHallBooking.class))).thenAnswer(inv -> {
            MarriageHallBooking saved = inv.getArgument(0);
            saved.setId(1);
            return saved;
        });

        HallBookingDTO result = service.addBooking(dto);

        assertEquals(1, result.getId());
        assertEquals("CONFIRMED", result.getBookingStatus());
    }

    @Test
    void rejectsPastDate() {
        HallBookingDTO dto = validDto();
        dto.setEventDate(LocalDate.now().minusDays(1));

        assertThrows(InvalidBookingException.class, () -> service.addBooking(dto));
        verify(repository, never()).save(any());
    }

    @Test
    void rejectsSmallCapacity() {
        HallBookingDTO dto = validDto();
        dto.setHallCapacity(50);

        assertThrows(InvalidBookingException.class, () -> service.addBooking(dto));
    }

    @Test
    void mapsDatabaseUniqueViolationToDoubleBooking() {
        HallBookingDTO dto = validDto();
        when(repository.countActiveBookings(eq("Royal Palace"), any(LocalDate.class))).thenReturn(0L);
        when(repository.save(any(MarriageHallBooking.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThrows(DoubleBookingException.class, () -> service.addBooking(dto));
    }
}
