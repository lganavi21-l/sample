package com.example.marriagehall.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

@Entity
@Table(name = "MarriageHallBookings",
       uniqueConstraints = @UniqueConstraint(name = "uk_active_hall_date", columnNames = "ActiveSlotKey"))
public class MarriageHallBooking {

    @Id
    @Column(name = "id")
    private Integer id;

    @NotBlank(message = "Customer name cannot be empty.")
    @Size(max = 100)
    @Column(name = "CustomerName", nullable = false, length = 100)
    private String customerName;

    @NotBlank(message = "Hall name cannot be empty.")
    @Size(max = 100)
    @Column(name = "HallName", nullable = false, length = 100)
    private String hallName;

    @NotNull(message = "Event date is required.")
    @Column(name = "EventDate", nullable = false)
    private LocalDate eventDate;

    @NotNull(message = "Hall capacity is required.")
    @Min(value = 51, message = "Hall capacity must be greater than 50.")
    @Column(name = "HallCapacity", nullable = false)
    private Integer hallCapacity;

    @NotNull(message = "Rent amount is required.")
    @DecimalMin(value = "0.0", inclusive = false, message = "Rent amount must be greater than zero.")
    @Column(name = "RentAmount", nullable = false, precision = 10, scale = 2)
    private BigDecimal rentAmount;

    @NotBlank(message = "Booking status is required.")
    @Pattern(regexp = "CONFIRMED|PENDING|CANCELLED",
             message = "Booking status must be CONFIRMED, PENDING or CANCELLED.")
    @Column(name = "BookingStatus", nullable = false, length = 20)
    private String bookingStatus;

    /**
     * Database-level double-booking guard. Holds "hallname|eventDate" while the booking is
     * active (CONFIRMED or PENDING) and NULL once it is CANCELLED. The column is UNIQUE, and a
     * unique column allows many NULLs, so cancelled bookings never block a date, but two active
     * bookings of the same hall and date can never be stored, even for simultaneous requests.
     */
    @Column(name = "ActiveSlotKey", length = 150)
    private String activeSlotKey;

    public MarriageHallBooking() {
    }

    @PrePersist
    @PreUpdate
    public void refreshActiveSlotKey() {
        boolean active = bookingStatus != null && !"CANCELLED".equalsIgnoreCase(bookingStatus.trim());
        if (active && hallName != null && eventDate != null) {
            this.activeSlotKey = hallName.trim().toLowerCase(Locale.ROOT) + "|" + eventDate;
        } else {
            this.activeSlotKey = null;
        }
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getHallName() { return hallName; }
    public void setHallName(String hallName) { this.hallName = hallName; }

    public LocalDate getEventDate() { return eventDate; }
    public void setEventDate(LocalDate eventDate) { this.eventDate = eventDate; }

    public Integer getHallCapacity() { return hallCapacity; }
    public void setHallCapacity(Integer hallCapacity) { this.hallCapacity = hallCapacity; }

    public BigDecimal getRentAmount() { return rentAmount; }
    public void setRentAmount(BigDecimal rentAmount) { this.rentAmount = rentAmount; }

    public String getBookingStatus() { return bookingStatus; }
    public void setBookingStatus(String bookingStatus) { this.bookingStatus = bookingStatus; }
}
