package com.paymatch.reconciliation;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Decides which open invoice an incoming payment belongs to.
 */
@SpringBootApplication
public class ReconciliationApplication {

    /** Starts the app: Spring creates its objects, then the web server listens on port 8083. */
    public static void main(String[] args) {
        SpringApplication.run(ReconciliationApplication.class, args);
    }
}
