package com.example.marriagehall.config;

import com.example.marriagehall.entity.MarriageHallBooking;
import com.example.marriagehall.repository.MarriageHallRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Adds a few starter bookings ONE time (the first time the application runs), so the Bookings
 * page is never blank - no SQL script needed. After that they are ordinary bookings: delete them
 * whenever you like and they will not come back.
 * Event dates are calculated from today, so they are always in the future.
 * Turn off with: marriagehall.seed-sample-data=false
 */
@Component
@ConditionalOnProperty(name = "marriagehall.seed-sample-data", havingValue = "true", matchIfMissing = true)
public class SampleDataLoader implements CommandLineRunner {

    private static final String MARKER = "sample-bookings-v1";

    private final MarriageHallRepository repository;
    private final SeedMarkerRepository markers;

    public SampleDataLoader(MarriageHallRepository repository, SeedMarkerRepository markers) {
        this.repository = repository;
        this.markers = markers;
    }

    @Override
    public void run(String... args) {
        if (markers.existsById(MARKER)) {
            return;
        }
        LocalDate today = LocalDate.now();
        List<MarriageHallBooking> samples = List.of(
                make("Ananya Shetty", "Royal Palace Hall",                 today.plusDays(30), 400, "85000.00",  "CONFIRMED"),
                make("Rohit Hegde",   "Sri Venkateshwara Kalyana Mantapa", today.plusDays(45), 600, "120000.00", "CONFIRMED"),
                make("Meera Prabhu",  "Shree Ganesh Mantap",               today.plusDays(60), 300, "60000.00",  "PENDING"),
                make("Karthik Bhat",  "Lakshmi Convention Hall",           today.plusDays(75), 800, "150000.00", "CONFIRMED"),
                make("Divya Kamath",  "Mangala Kalyana Mandira",           today.plusDays(90), 500, "95000.00",  "PENDING"));
        for (MarriageHallBooking b : samples) {
            // skip a sample only if that hall is already taken on that date
            if (repository.countActiveBookings(b.getHallName(), b.getEventDate()) > 0) {
                continue;
            }
            Integer max = repository.findMaxId();
            b.setId((max == null ? 0 : max) + 1);   // next ID = highest existing ID + 1
            b.refreshActiveSlotKey();
            repository.save(b);
        }
        markers.save(new SeedMarker(MARKER));
    }

    private MarriageHallBooking make(String customer, String hall, LocalDate date,
                                     int capacity, String rent, String status) {
        MarriageHallBooking b = new MarriageHallBooking();
        b.setCustomerName(customer);
        b.setHallName(hall);
        b.setEventDate(date);
        b.setHallCapacity(capacity);
        b.setRentAmount(new BigDecimal(rent));
        b.setBookingStatus(status);
        return b;
    }
}
