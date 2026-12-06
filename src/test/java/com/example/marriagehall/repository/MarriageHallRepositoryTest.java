package com.example.marriagehall.repository;

import com.example.marriagehall.entity.MarriageHallBooking;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest
class MarriageHallRepositoryTest {

    @Autowired
    private MarriageHallRepository repository;

    private void save(String hall, LocalDate date, int capacity, String status) {
        MarriageHallBooking b = new MarriageHallBooking();
        b.setId(repository.findMaxId() + 1);
        b.setCustomerName("Test Customer");
        b.setHallName(hall);
        b.setEventDate(date);
        b.setHallCapacity(capacity);
        b.setRentAmount(new BigDecimal("50000.00"));
        b.setBookingStatus(status);
        repository.saveAndFlush(b);
    }

    @Test
    void customQueriesWork() {
        save("Hall A", LocalDate.of(2030, 1, 10), 100, "CONFIRMED");
        save("Hall B", LocalDate.of(2030, 2, 10), 300, "PENDING");
        save("Hall C", LocalDate.of(2030, 3, 10), 500, "CANCELLED");

        List<MarriageHallBooking> inRange =
                repository.findByEventDateBetween(LocalDate.of(2030, 1, 1), LocalDate.of(2030, 2, 28));
        assertEquals(2, inRange.size());
        assertEquals(2, repository.findByHallCapacityGreaterThanEqual(300).size());
        assertEquals(1, repository.findByBookingStatusIgnoreCase("confirmed").size());
    }

    @Test
    void activeBookingCountIgnoresCancelled() {
        LocalDate date = LocalDate.of(2030, 5, 5);
        save("Hall A", date, 100, "CANCELLED");
        assertEquals(0, repository.countActiveBookings("hall a", date));
        save("Hall A", date, 100, "CONFIRMED");
        assertEquals(1, repository.countActiveBookings("HALL A", date));
    }
}
