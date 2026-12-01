package kitchen.sink.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class AuthApplication {

	/** Starts the Spring Boot application. */
	public static void main(String[] args) {
		SpringApplication.run(AuthApplication.class, args);
	}

}
