package ch.bbw.ticketmanagement;

import ch.clip.trackzilla.common.PersonDto;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import reactor.core.publisher.Mono;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Circuit Breaker im Spring-Kontext: Annotation (AOP), Konfiguration aus application.properties
 * und Zustandswechsel. TicketClient und UserClient sind gemockt, Eureka ist aus.
 */
@SpringBootTest(properties = "eureka.client.enabled=false")
class TicketCircuitBreakerTest {

    private static final String NAME = "ticket-service-cb";

    @Autowired
    private TicketRestController controller; // AOP-Proxy mit @CircuitBreaker und @TimeLimiter

    @Autowired
    private CircuitBreakerRegistry circuitBreakers;

    @Autowired
    private TimeLimiterRegistry timeLimiters;

    @MockitoBean
    private TicketClient ticketClient;

    @MockitoBean
    private UserClient userClient;

    private CircuitBreaker breaker;

    @BeforeEach
    void setUp() {
        breaker = circuitBreakers.circuitBreaker(NAME);
        breaker.reset(); // jeder Test startet mit CLOSED und leerem Fenster
        when(ticketClient.getTicketById(anyInt()))
                .thenAnswer(inv -> Mono.just(new Ticket("Ticket", "Beschreibung", 1, 2)));
    }

    @Test
    void konfigurationAusApplicationPropertiesIstAktiv() {
        CircuitBreakerConfig config = breaker.getCircuitBreakerConfig();
        assertThat(config.getSlidingWindowSize()).isEqualTo(10);
        assertThat(config.getMinimumNumberOfCalls()).isEqualTo(5);
        assertThat(config.getFailureRateThreshold()).isEqualTo(50f);
        assertThat(config.getWaitIntervalFunctionInOpenState().apply(1)).isEqualTo(10_000L);
        assertThat(config.getPermittedNumberOfCallsInHalfOpenState()).isEqualTo(3);
        assertThat(timeLimiters.timeLimiter(NAME).getTimeLimiterConfig().getTimeoutDuration())
                .isEqualTo(Duration.ofSeconds(2));
    }

    @Test
    void breakerOeffnetNachFuenfFehlernUndRuftDenServiceDannNichtMehrAuf() throws Exception {
        when(userClient.getUserById(anyInt())).thenReturn(Mono.error(new IllegalStateException("user-management-service down")));

        for (int aufruf = 1; aufruf <= 4; aufruf++) {
            assertThat(controller.getTicket(1).block().getTitle()).isEqualTo("Fallback Ticket");
            assertThat(breaker.getState()).as("Aufruf %d: weniger als 5 Aufrufe im Fenster", aufruf)
                    .isEqualTo(CircuitBreaker.State.CLOSED);
        }
        controller.getTicket(1).block(); // 5. Fehler: 5 von 5 = 100 % >= 50 %
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        assertThat(controller.getTicket(1).block().getTitle()).isEqualTo("Fallback Ticket");
        assertThat(breaker.getMetrics().getNumberOfNotPermittedCalls()).isEqualTo(1);
        verify(userClient, times(5)).getUserById(2); // der 6. Aufruf erreicht den User-Service nicht
    }

    @Test
    void erfolgreicheAufrufeLiefernDasOriginal() throws Exception {
        when(userClient.getUserById(anyInt())).thenReturn(Mono.just(new PersonDto(2, "Toya", "Stewart", "UX-Engineer")));

        assertThat(controller.getTicket(1).block().getTitle()).isEqualTo("Ticket");
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(breaker.getMetrics().getNumberOfSuccessfulCalls()).isEqualTo(1);
    }

    @Test
    void timeLimiterBrichtNachZweiSekundenAbUndLiefertDenFallback() throws Exception {
        when(userClient.getUserById(anyInt())).thenReturn(Mono.never()); // User-Service antwortet nie

        long start = System.nanoTime();
        Ticket ticket = controller.getTicket(1).block(Duration.ofSeconds(5));
        long millis = Duration.ofNanos(System.nanoTime() - start).toMillis();

        assertThat(ticket.getTitle()).isEqualTo("Fallback Ticket");
        assertThat(millis).isBetween(1_900L, 4_000L);
        assertThat(breaker.getMetrics().getNumberOfFailedCalls()).isEqualTo(1);
    }

    @Test
    void unbekannteIdLiefertFehlerUndZaehltNichtAlsAusfall() {
        when(ticketClient.getTicketById(99)).thenReturn(Mono.error(new TicketNotFoundException(99)));

        for (int aufruf = 1; aufruf <= 6; aufruf++) {
            assertThatThrownBy(() -> controller.getTicket(99).block())
                    .isInstanceOf(TicketNotFoundException.class);
        }
        // ignoreExceptions: 6 unbekannte IDs öffnen den Breaker nicht und zählen nicht als Fehler
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(breaker.getMetrics().getNumberOfFailedCalls()).isZero();
    }

    @Test
    void falscherInstanznameBekommtStillDieStandardKonfiguration() {
        // So verhält sich @CircuitBreaker(name = "ticket-servcie-cb") mit Tippfehler:
        // kein Fehler beim Start, aber eine neue Instanz mit den Resilience4j-Defaults.
        CircuitBreakerConfig config = circuitBreakers.circuitBreaker("ticket-servcie-cb").getCircuitBreakerConfig();
        assertThat(config.getSlidingWindowSize()).isEqualTo(100);
        assertThat(config.getMinimumNumberOfCalls()).isEqualTo(100);
        assertThat(config.getWaitIntervalFunctionInOpenState().apply(1)).isEqualTo(60_000L);
        assertThat(timeLimiters.timeLimiter("ticket-servcie-cb").getTimeLimiterConfig().getTimeoutDuration())
                .isEqualTo(Duration.ofSeconds(1));
    }
}
