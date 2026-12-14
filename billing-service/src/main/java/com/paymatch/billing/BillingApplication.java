package com.paymatch.billing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Owns customers and invoices, and marks an invoice paid when its payment is matched.
 */
@SpringBootApplication
public class BillingApplication {

    /** Starts the app: Spring creates its objects, then the web server listens on port 8081. */
    public static void main(String[] args) {
        SpringApplication.run(BillingApplication.class, args);
    }
}
