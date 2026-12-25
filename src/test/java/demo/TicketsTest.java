package demo;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TicketsTest {
    @Test void validateInput() {
        assertTrue(new Tickets.Ticket("修复升级", "P1").valid());
        assertFalse(new Tickets.Ticket("  ", "P1").valid());
        assertFalse(new Tickets.Ticket("升级", "P4").valid());
        assertFalse(new Tickets.Ticket("x".repeat(81), "P2").valid());
    }
}
