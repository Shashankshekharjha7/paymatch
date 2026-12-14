package com.paymatch.banksimulator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Plays the bank during development by putting fake credit messages on IBM MQ.
 */
@SpringBootApplication
public class BankSimulatorApplication {

    /** Starts the app: Spring creates its objects, then the web server listens on port 8090. */
    public static void main(String[] args) {
        SpringApplication.run(BankSimulatorApplication.class, args);
    }
}
