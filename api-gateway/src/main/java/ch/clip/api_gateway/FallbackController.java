package ch.clip.api_gateway;

import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Ziel des Gateway-Filters CircuitBreaker (fallbackUri: forward:/fallback/tickets).
 * Statt eines rohen 500/503 bekommt der Client eine klare JSON-Antwort mit dem Grund.
 */
@RestController
public class FallbackController {

    @RequestMapping("/fallback/tickets")
    public ResponseEntity<Map<String, Object>> tickets(ServerWebExchange exchange) {
        Throwable cause = exchange.getAttribute(ServerWebExchangeUtils.CIRCUITBREAKER_EXECUTION_EXCEPTION_ATTR);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", HttpStatus.SERVICE_UNAVAILABLE.value());
        body.put("error", "ticket-management-service ist nicht erreichbar");
        body.put("cause", cause == null ? "unbekannt" : cause.getClass().getSimpleName());
        body.put("source", "api-gateway fallback");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }
}
