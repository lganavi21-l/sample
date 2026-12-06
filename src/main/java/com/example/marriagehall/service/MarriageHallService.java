package com.example.marriagehall.service;

import com.example.marriagehall.dto.HallBookingDTO;
import com.example.marriagehall.dto.HallInfoDTO;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface MarriageHallService {

    HallBookingDTO addBooking(HallBookingDTO dto);

    List<HallBookingDTO> getAllBookings();

    HallBookingDTO getBookingById(Integer id);

    HallBookingDTO updateBooking(Integer id, HallBookingDTO dto);

    /** Marks the booking as CANCELLED (the row is kept for history). */
    void cancelBooking(Integer id);

    /** Permanently removes the booking row. */
    void deleteBooking(Integer id);

    List<HallBookingDTO> searchByDateRange(LocalDate start, LocalDate end);

    List<HallBookingDTO> searchByMinCapacity(Integer minCapacity);

    List<HallBookingDTO> searchByStatus(String status);

    Map<String, Object> checkAvailability(String hallName, LocalDate eventDate);

    Map<String, Object> getStatistics();

    /** All halls (mantaps) of the venue with hall number, capacity and standard rent. */
    List<HallInfoDTO> getHalls();
}
