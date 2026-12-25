package demo;

import java.util.*;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@SpringBootApplication
@RestController
public class Tickets {
    public static void main(String[] args) {
        SpringApplication.run(Tickets.class, args);
    }

    private final JdbcTemplate db;
    private final Environment config;

    Tickets(JdbcTemplate db, Environment config) {
        this.db = db;
        this.config = config;
    }

    record Ticket(String title, String priority) {
        boolean valid() {
            return title != null && !title.isBlank() && title.length() <= 80
                && priority != null && Set.of("P1","P2","P3").contains(priority);
        }
    }

    private String env() { return config.getProperty("AIOS_ENV", "local"); }

    private ResponseEntity<?> reply(int code, Map<String, ?> fields) {
        String trace = UUID.randomUUID().toString();
        var body = new HashMap<String,Object>(fields);
        body.put("trace_id", trace);
        var logger = LoggerFactory.getLogger(Tickets.class);
        (code >= 500 ? logger.atError() : code >= 400 ? logger.atWarn() : logger.atInfo())
            .log("trace_id={} status={} env={} error={}",trace,code,env(),fields.get("error"));
        return ResponseEntity.status(code).header("X-Trace-Id",trace).body(body);
    }

    @GetMapping("/health")
    ResponseEntity<?> health() {
        db.queryForList("SELECT id FROM tickets LIMIT 1");
        if ("1".equals(config.getProperty("FAIL_HEALTH")))
            return reply(503, Map.of("error","readiness simulation"));
        return ResponseEntity.ok(Map.of("status","ok","env",env()));
    }

    @GetMapping("/api/version")
    ResponseEntity<?> version() {
        return reply(200,Map.of("version",config.getRequiredProperty("app.version"),
            "env",env(),"team",config.getProperty("TEAM_NAME","交付组")));
    }

    @GetMapping("/api/tickets")
    ResponseEntity<?> list() {
        return reply(200,Map.of("items",db.queryForList(
            "SELECT id,title,priority,stage FROM tickets ORDER BY priority,id DESC LIMIT 200")));
    }

    @PostMapping("/api/tickets")
    ResponseEntity<?> add(@RequestBody Ticket t) {
        if (!t.valid()) return reply(400,Map.of("error","请检查标题和优先级"));
        Long id = db.queryForObject("INSERT INTO tickets(title,priority) VALUES (?,?) RETURNING id",
            Long.class,t.title().strip(),t.priority());
        return reply(201,Map.of("id",id));
    }

    @PostMapping("/api/tickets/{id}/advance/{stage}")
    ResponseEntity<?> advance(@PathVariable long id,@PathVariable int stage) {
        int count = db.update("UPDATE tickets SET stage=stage+1 WHERE id=? AND stage=? AND stage<2",id,stage);
        return count == 1 ? reply(200,Map.of("ok",true))
            : reply(409,Map.of("error","工单不存在或状态已变化，请刷新"));
    }

    @GetMapping("/api/simulate")
    ResponseEntity<?> simulate() { return reply(500,Map.of("error","模拟上游超时")); }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<?> unavailable() { return reply(503,Map.of("error","数据库访问失败")); }
}
