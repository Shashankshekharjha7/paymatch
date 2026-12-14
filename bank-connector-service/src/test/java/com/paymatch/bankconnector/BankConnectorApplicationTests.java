package com.paymatch.bankconnector;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Catches broken wiring or settings at build time, before anyone runs the app.
 */
@SpringBootTest
class BankConnectorApplicationTests {

    /** Passes if Spring can start the app. The body is empty because a failed start fails the test. */
    @Test
    void contextLoads() {
    }
}
