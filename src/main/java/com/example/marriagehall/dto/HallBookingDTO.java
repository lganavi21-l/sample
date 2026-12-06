package com.example.marriagehall.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Request/response object exchanged with the browser. */
public class HallBookingDTO {

    private Integer id;

    @NotBlank(message = "Customer name cannot be empty.")
    @Size(max = 100, message = "Customer name must be at most 100 characters.")
    @Pattern(regexp = "^[^0-9]*$", message = "Customer name must not contain numbers.")
    private String customerName;

    @NotBlank(message = "Hall name cannot be empty.")
    @Size(max = 100, message = "Hall name must be at most 100 characters.")
    private String hallName;

    @NotNull(message = "Event date is required.")
    @Future(message = "Event date must be in the future.")
    private LocalDate eventDate;

    @NotNull(message = "Hall capacity is required.")
    @Min(value = 51, message = "Hall capacity must be greater than 50.")
    private Integer hallCapacity;

    @NotNull(message = "Rent amount is required.")
    @DecimalMin(value = "0.0", inclusive = false, message = "Rent amount must be greater than zero.")
    @Digits(integer = 8, fraction = 2, message = "Rent amount allows up to 8 digits and 2 decimals.")
    private BigDecimal rentAmount;

    @NotBlank(message = "Booking status is required.")
    @Pattern(regexp = "(?i)CONFIRMED|PENDING|CANCELLED",
             message = "Booking status must be CONFIRMED, PENDING or CANCELLED.")
    private String bookingStatus;

    public HallBookingDTO() {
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
