package kitchen.sink.demo;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/** Starts the whole application; MongoDB is only contacted when a query runs. */
@SpringBootTest
@TestPropertySource(locations = "classpath:jwt-test.properties")
class AuthApplicationTests {

	@Test
	void contextLoads() {
	}

}
