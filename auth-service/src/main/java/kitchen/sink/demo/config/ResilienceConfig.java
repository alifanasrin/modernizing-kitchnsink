package kitchen.sink.demo.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * Turns on {@code @Retryable}. The retry advice must wrap the transaction advice (whose order is the lowest
 * precedence), otherwise a retry would run inside the same, already failed, transaction instead of starting a new one.
 */
@Configuration
@EnableResilientMethods(order = Ordered.LOWEST_PRECEDENCE - 100)
public class ResilienceConfig {
}
