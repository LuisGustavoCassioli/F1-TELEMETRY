package com.raceengineer.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

public record UdpConfigDto(
        @NotBlank(message = "Bind address cannot be blank")
        String bindAddress,

        @Min(value = 1024, message = "Port must be between 1024 and 65535")
        @Max(value = 65535, message = "Port must be between 1024 and 65535")
        int port,

        @Min(value = 2020, message = "Expected format must be a valid F1 UDP format year (e.g. 2025)")
        @Max(value = 2030, message = "Expected format must be a valid F1 UDP format year")
        int expectedFormat,

        @Min(value = 10, message = "Send rate must be between 10Hz and 120Hz")
        @Max(value = 120, message = "Send rate must be between 10Hz and 120Hz")
        int sendRateHz,

        List<String> detectedLocalIps
) {
}
