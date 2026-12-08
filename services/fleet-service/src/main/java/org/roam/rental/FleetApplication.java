package org.roam.rental;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
/** fleet-service - the staff board on port 8084. Booking still decides if car is = free or not */
@SpringBootApplication
public class FleetApplication {
    public static void main(String[] args) {
       SpringApplication.run(FleetApplication.class, args);
    }
}
