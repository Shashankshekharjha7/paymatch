package com.paymatch.bankconnector;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Takes credit messages from the bank's IBM MQ queue and passes them on through Kafka.
 */
@SpringBootApplication
public class BankConnectorApplication {

    /** Starts the app: Spring creates its objects, then the web server listens on port 8082. */
    public static void main(String[] args) {
        SpringApplication.run(BankConnectorApplication.class, args);
    }
}
