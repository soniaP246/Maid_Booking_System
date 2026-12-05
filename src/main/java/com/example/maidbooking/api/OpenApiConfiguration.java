package com.example.maidbooking.api;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {
    @Bean
    OpenAPI maidBookingOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Maid Booking Service API")
                .version("1.0.0")
                .description("Maid discovery, onboarding, bookings, mocked payments, and cancellation."));
    }
}
