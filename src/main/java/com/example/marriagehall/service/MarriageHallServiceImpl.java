package com.example.marriagehall.service;

import com.example.marriagehall.dto.HallBookingDTO;
import com.example.marriagehall.dto.HallInfoDTO;
import com.example.marriagehall.entity.MarriageHallBooking;
import com.example.marriagehall.exception.DoubleBookingException;
import com.example.marriagehall.exception.InvalidBookingException;
import com.example.marriagehall.exception.ResourceNotFoundException;
import com.example.marriagehall.repository.MarriageHallRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class MarriageHallServiceImpl implements MarriageHallService {

    static final String CANCELLED = "CANCELLED";
    static final String CONFIRMED = "CONFIRMED";
    static final String PENDING = "PENDING";
    static final String ALREADY_BOOKED_MESSAGE = "This hall is already booked for the selected date.";

    private static final Set<String> VALID_STATUSES = Set.of(CONFIRMED, PENDING, CANCELLED);

    /** Hall (mantap) catalogue of the venue. Edit this list to add or rename halls. */
    private static final List<HallInfoDTO> HALLS = List.of(
            new HallInfoDTO("H-01", "Royal Palace Hall", 400, new BigDecimal("85000.00"),
                    "Grand air-conditioned hall with a stage and a dining area."),
            new HallInfoDTO("H-02", "Sri Venkateshwara Kalyana Mantapa", 600, new BigDecimal("120000.00"),
                    "Traditional kalyana mantapa with a large muhurtham stage."),
            new HallInfoDTO("H-03", "Shree Ganesh Mantap", 300, new BigDecimal("60000.00"),
                    "Mid-size mantap, ideal for engagements and receptions."),
            new HallInfoDTO("H-04", "Lakshmi Convention Hall", 800, new BigDecimal("150000.00"),
                    "Our biggest hall with parking for 200 vehicles."),
            new HallInfoDTO("H-05", "Mangala Kalyana Mandira", 500, new BigDecimal("95000.00"),
                    "Spacious hall with a separate bridal room."),
            new HallInfoDTO("H-06", "Grand Orchid Banquet", 250, new BigDecimal("70000.00"),
                    "Modern banquet hall for small, elegant events."),
            new HallInfoDTO("H-07", "Sai Krishna Mantap", 350, new BigDecimal("75000.00"),
                    "Garden-facing mantap with an open-air lawn."),
            new HallInfoDTO("H-08", "Tulunadu Sabhangana", 700, new BigDecimal("110000.00"),
                    "Large auditorium-style hall with a green room.")
    );

    private final MarriageHallRepository repository;

    public MarriageHallServiceImpl(MarriageHallRepository repository) {
        this.repository = repository;
    }

    // ------------------------------------------------------------------
    // Create / update. Two layers protect against double booking:
    // 1) these methods are synchronized and NOT @Transactional, so the check and the save run
    //    one after another and the save is committed before the lock is released;
    // 2) the unique ActiveSlotKey column makes the database refuse a duplicate anyway.
    // ------------------------------------------------------------------

    @Override
    public synchronized HallBookingDTO addBooking(HallBookingDTO dto) {
        validate(dto);
        normalize(dto);

        if (!CANCELLED.equals(dto.getBookingStatus())
                && repository.countActiveBookings(dto.getHallName(), dto.getEventDate()) > 0) {
            throw new DoubleBookingException(ALREADY_BOOKED_MESSAGE);
        }

        MarriageHallBooking entity = toEntity(dto);
        // New ID is always (highest existing ID + 1), so numbers never jump ahead of the existing records.
        Integer maxId = repository.findMaxId();
        entity.setId((maxId == null ? 0 : maxId) + 1);
        return toDto(saveGuarded(entity));
    }

    @Override
    public synchronized HallBookingDTO updateBooking(Integer id, HallBookingDTO dto) {
        MarriageHallBooking existing = findOrThrow(id);
        validate(dto);
        normalize(dto);

        // The booking being edited must not conflict with itself, so its own ID is excluded.
        if (!CANCELLED.equals(dto.getBookingStatus())
                && repository.countActiveBookingsExcluding(dto.getHallName(), dto.getEventDate(), id) > 0) {
            throw new DoubleBookingException(ALREADY_BOOKED_MESSAGE);
        }

        existing.setCustomerName(dto.getCustomerName());
        existing.setHallName(dto.getHallName());
        existing.setEventDate(dto.getEventDate());
        existing.setHallCapacity(dto.getHallCapacity());
        existing.setRentAmount(dto.getRentAmount());
        existing.setBookingStatus(dto.getBookingStatus());
        return toDto(saveGuarded(existing));
    }

    @Override
    public synchronized void cancelBooking(Integer id) {
        MarriageHallBooking existing = findOrThrow(id);
        existing.setBookingStatus(CANCELLED);
        saveGuarded(existing);
    }

    @Override
    public synchronized void deleteBooking(Integer id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Booking not found with ID: " + id);
        }
        repository.deleteById(id);
    }

    // ------------------------------------------------------------------
    // Read operations
    // ------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public List<HallBookingDTO> getAllBookings() {
        return toSortedDtos(repository.findAll());
    }

    @Override
    @Transactional(readOnly = true)
    public HallBookingDTO getBookingById(Integer id) {
        return toDto(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<HallBookingDTO> searchByDateRange(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            throw new InvalidBookingException("Both start and end dates are required.");
        }
        if (end.isBefore(start)) {
            throw new InvalidBookingException("End date cannot be before start date.");
        }
        return toSortedDtos(repository.findByEventDateBetween(start, end));
    }

    @Override
    @Transactional(readOnly = true)
    public List<HallBookingDTO> searchByMinCapacity(Integer minCapacity) {
        if (minCapacity == null || minCapacity < 0) {
            throw new InvalidBookingException("Minimum capacity must be zero or more.");
        }
        return toSortedDtos(repository.findByHallCapacityGreaterThanEqual(minCapacity));
    }

    @Override
    @Transactional(readOnly = true)
    public List<HallBookingDTO> searchByStatus(String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase();
        if (!VALID_STATUSES.contains(normalized)) {
            throw new InvalidBookingException("Booking status must be CONFIRMED, PENDING or CANCELLED.");
        }
        return toSortedDtos(repository.findByBookingStatusIgnoreCase(normalized));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> checkAvailability(String hallName, LocalDate eventDate) {
        if (hallName == null || hallName.isBlank()) {
            throw new InvalidBookingException("Hall name cannot be empty.");
        }
        if (eventDate == null) {
            throw new InvalidBookingException("Event date is required.");
        }
        String name = hallName.trim();
        boolean available = repository.countActiveBookings(name, eventDate) == 0;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("hallName", name);
        result.put("eventDate", eventDate.toString());
        result.put("available", available);
        result.put("message", available
                ? "The hall is available on the selected date."
                : ALREADY_BOOKED_MESSAGE);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getStatistics() {
        BigDecimal confirmedRevenue = repository.findByBookingStatusIgnoreCase(CONFIRMED).stream()
                .map(MarriageHallBooking::getRentAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalBookings", repository.count());
        stats.put("confirmedBookings", repository.countByBookingStatusIgnoreCase(CONFIRMED));
        stats.put("pendingBookings", repository.countByBookingStatusIgnoreCase(PENDING));
        stats.put("cancelledBookings", repository.countByBookingStatusIgnoreCase(CANCELLED));
        stats.put("confirmedRevenue", confirmedRevenue);
        return stats;
    }

    @Override
    public List<HallInfoDTO> getHalls() {
        return HALLS;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * Saves the booking. The unique ActiveSlotKey column is the last line of defence: if two
     * requests slip past the check at the same time, the database rejects the second one.
     */
    private MarriageHallBooking saveGuarded(MarriageHallBooking booking) {
        booking.refreshActiveSlotKey();
        try {
            return repository.save(booking);
        } catch (DataIntegrityViolationException ex) {
            throw new DoubleBookingException(ALREADY_BOOKED_MESSAGE);
        }
    }

    private MarriageHallBooking findOrThrow(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with ID: " + id));
    }

    /** Business rules (also enforced by Bean Validation on the DTO). */
    private void validate(HallBookingDTO dto) {
        if (dto == null) {
            throw new InvalidBookingException("Booking details are required.");
        }
        if (dto.getCustomerName() == null || dto.getCustomerName().isBlank()) {
            throw new InvalidBookingException("Customer name cannot be empty.");
        }
        if (dto.getCustomerName().chars().anyMatch(Character::isDigit)) {
            throw new InvalidBookingException("Customer name must not contain numbers.");
        }
        if (dto.getHallName() == null || dto.getHallName().isBlank()) {
            throw new InvalidBookingException("Hall name cannot be empty.");
        }
        if (dto.getEventDate() == null || !dto.getEventDate().isAfter(LocalDate.now())) {
            throw new InvalidBookingException("Event date must be in the future.");
        }
        if (dto.getHallCapacity() == null || dto.getHallCapacity() <= 50) {
            throw new InvalidBookingException("Hall capacity must be greater than 50.");
        }
        if (dto.getRentAmount() == null || dto.getRentAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidBookingException("Rent amount must be greater than zero.");
        }
        String status = dto.getBookingStatus() == null ? "" : dto.getBookingStatus().trim().toUpperCase();
        if (!VALID_STATUSES.contains(status)) {
            throw new InvalidBookingException("Booking status must be CONFIRMED, PENDING or CANCELLED.");
        }
    }

    private void normalize(HallBookingDTO dto) {
        dto.setCustomerName(dto.getCustomerName().trim());
        dto.setHallName(dto.getHallName().trim());
        dto.setBookingStatus(dto.getBookingStatus().trim().toUpperCase());
    }

    private List<HallBookingDTO> toSortedDtos(List<MarriageHallBooking> bookings) {
        return bookings.stream()
                .sorted(Comparator.comparing(MarriageHallBooking::getEventDate)
                        .thenComparing(MarriageHallBooking::getId))
                .map(this::toDto)
                .toList();
    }

    private HallBookingDTO toDto(MarriageHallBooking e) {
        HallBookingDTO dto = new HallBookingDTO();
        dto.setId(e.getId());
        dto.setCustomerName(e.getCustomerName());
        dto.setHallName(e.getHallName());
        dto.setEventDate(e.getEventDate());
        dto.setHallCapacity(e.getHallCapacity());
        dto.setRentAmount(e.getRentAmount());
        dto.setBookingStatus(e.getBookingStatus());
        return dto;
    }

    private MarriageHallBooking toEntity(HallBookingDTO dto) {
        MarriageHallBooking e = new MarriageHallBooking();
        e.setId(dto.getId());
        e.setCustomerName(dto.getCustomerName());
        e.setHallName(dto.getHallName());
        e.setEventDate(dto.getEventDate());
        e.setHallCapacity(dto.getHallCapacity());
        e.setRentAmount(dto.getRentAmount());
        e.setBookingStatus(dto.getBookingStatus());
        return e;
    }
}
