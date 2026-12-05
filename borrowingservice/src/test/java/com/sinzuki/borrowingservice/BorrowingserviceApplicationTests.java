package com.sinzuki.borrowingservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "axon.axonserver.enabled=false"
})
class BorrowingserviceApplicationTests {

    @Test
    void contextLoads() {
    }
}
