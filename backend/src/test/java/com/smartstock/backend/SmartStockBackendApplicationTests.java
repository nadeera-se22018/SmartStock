package com.smartstock.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
	"jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
	"jwt.expiration-ms=3600000",
	"spring.kafka.listener.auto-startup=false"
})
class SmartStockBackendApplicationTests {

	@Test
	void contextLoads() {
	}

}
