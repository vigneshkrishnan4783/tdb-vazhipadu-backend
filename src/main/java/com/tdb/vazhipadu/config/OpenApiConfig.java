package com.tdb.vazhipadu.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI vazhipaduOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("TDB Vazhipadu Booking API")
                        .version("v1")
                        .description("Temple offering (vazhipadu) catalogue, booking, search, quota enforcement, cancellation, and IST daily collection reporting API."));
    }
}
