package ma.emsi.releves;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class RelevesServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(RelevesServiceApplication.class, args);
    }
}
