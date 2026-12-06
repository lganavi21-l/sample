package com.example.marriagehall.repository;

import com.example.marriagehall.entity.MarriageHallBooking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface MarriageHallRepository extends JpaRepository<MarriageHallBooking, Integer> {

    /** Highest booking ID currently stored (0 when the table is empty). Used to give the next ID = max + 1. */
    @Query("SELECT COALESCE(MAX(b.id), 0) FROM MarriageHallBooking b")
    Integer findMaxId();

    List<MarriageHallBooking> findByEventDateBetween(LocalDate start, LocalDate end);

    List<MarriageHallBooking> findByHallCapacityGreaterThanEqual(Integer capacity);

    List<MarriageHallBooking> findByBookingStatusIgnoreCase(String status);

    long countByBookingStatusIgnoreCase(String status);

    /**
     * Number of ACTIVE (not cancelled) bookings of a hall on a date.
     * A value greater than zero means the hall is already booked.
     */
    @Query("SELECT COUNT(b) FROM MarriageHallBooking b "
         + "WHERE LOWER(b.hallName) = LOWER(:hallName) "
         + "AND b.eventDate = :eventDate "
         + "AND UPPER(b.bookingStatus) <> 'CANCELLED'")
    long countActiveBookings(@Param("hallName") String hallName,
                             @Param("eventDate") LocalDate eventDate);

    /** Same check, but ignores one booking (used while updating that booking). */
    @Query("SELECT COUNT(b) FROM MarriageHallBooking b "
         + "WHERE LOWER(b.hallName) = LOWER(:hallName) "
         + "AND b.eventDate = :eventDate "
         + "AND UPPER(b.bookingStatus) <> 'CANCELLED' "
         + "AND b.id <> :excludeId")
    long countActiveBookingsExcluding(@Param("hallName") String hallName,
                                      @Param("eventDate") LocalDate eventDate,
                                      @Param("excludeId") Integer excludeId);
}
