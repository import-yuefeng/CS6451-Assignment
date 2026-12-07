package org.roam.rental;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.roam.rental.proxy.RouteTable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** The whole gateway starts: every bean can be built (no database or service is called while starting). */
@SpringBootTest(properties = {"db.url=http://localhost:1", "db.secret=test"})
class GatewayStartsTest {

    @Autowired
    RouteTable routes;

    @Test
    void contextStartsWithTheConfiguredServices() {
        assertEquals("http://localhost:8085", routes.baseUrl("booking"));
        assertEquals("http://localhost:8083", routes.baseUrl("pricing"));
    }
}
