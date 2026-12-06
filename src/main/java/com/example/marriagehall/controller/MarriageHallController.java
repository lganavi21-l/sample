package com.example.marriagehall.controller;

import com.example.marriagehall.dto.HallBookingDTO;
import com.example.marriagehall.dto.HallInfoDTO;
import com.example.marriagehall.service.MarriageHallService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/hall-bookings")
public class MarriageHallController {

    private final MarriageHallService service;

    public MarriageHallController(MarriageHallService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<HallBookingDTO> addBooking(@Valid @RequestBody HallBookingDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.addBooking(dto));
    }

    @GetMapping
    public ResponseEntity<List<HallBookingDTO>> getAllBookings() {
        return ResponseEntity.ok(service.getAllBookings());
    }

    @GetMapping("/{id}")
    public ResponseEntity<HallBookingDTO> getBookingById(@PathVariable Integer id) {
        return ResponseEntity.ok(service.getBookingById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<HallBookingDTO> updateBooking(@PathVariable Integer id,
                                                        @Valid @RequestBody HallBookingDTO dto) {
        return ResponseEntity.ok(service.updateBooking(id, dto));
    }

    /**
     * Cancels a booking (status becomes CANCELLED and the row is kept).
     * Add ?permanent=true to remove the row from the database completely.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancelBooking(@PathVariable Integer id,
                                              @RequestParam(defaultValue = "false") boolean permanent) {
        if (permanent) {
            service.deleteBooking(id);
        } else {
            service.cancelBooking(id);
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/reports/dates")
    public ResponseEntity<List<HallBookingDTO>> dateRangeReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return ResponseEntity.ok(service.searchByDateRange(start, end));
    }

    @GetMapping("/reports/capacity")
    public ResponseEntity<List<HallBookingDTO>> capacityReport(@RequestParam Integer minCapacity) {
        return ResponseEntity.ok(service.searchByMinCapacity(minCapacity));
    }

    @GetMapping("/reports/status")
    public ResponseEntity<List<HallBookingDTO>> statusReport(@RequestParam String status) {
        return ResponseEntity.ok(service.searchByStatus(status));
    }

    @GetMapping("/reports/summary")
    public ResponseEntity<Map<String, Object>> summary() {
        return ResponseEntity.ok(service.getStatistics());
    }

    /** Hall (mantap) catalogue used by the hall drop-down. */
    @GetMapping("/halls")
    public ResponseEntity<List<HallInfoDTO>> halls() {
        return ResponseEntity.ok(service.getHalls());
    }

    @GetMapping("/availability")
    public ResponseEntity<Map<String, Object>> availability(
            @RequestParam String hallName,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate eventDate) {
        return ResponseEntity.ok(service.checkAvailability(hallName, eventDate));
    }
}
