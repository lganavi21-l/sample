package com.example.marriagehall.dto;

import java.math.BigDecimal;

/** One hall (mantap) of the venue catalogue, used in the hall drop-down. */
public record HallInfoDTO(String hallNumber,
                          String hallName,
                          Integer hallCapacity,
                          BigDecimal rentAmount,
                          String description) {
}
