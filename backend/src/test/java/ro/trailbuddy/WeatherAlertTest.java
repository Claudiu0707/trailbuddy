package ro.trailbuddy;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import ro.trailbuddy.entity.DailyForecast;
import ro.trailbuddy.entity.WarningLevel;
import ro.trailbuddy.integration.IntegrationException;
import ro.trailbuddy.integration.WeatherClient;

import java.time.*;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Behaviour that needs a "real" provider: alerts, and what happens when it goes down. */
class WeatherAlertTest extends IntegrationTest {
    @MockitoBean WeatherClient client;

    @Test
    void warnsUpcomingTripsAndKeepsTheLastRealForecastDuringAnOutage() throws Exception {
        long region = body(post("/regions", admin, "{\"name\":\"W%d\",\"boundary\":[[45,25],[45,26],[46,26]]}"
                .formatted(System.nanoTime()))).get("id").asLong();
        Session ana = newUser();
        post("/adventures", ana, "{\"title\":\"Ridge\",\"regionId\":%d,\"startAt\":\"%s\"}"
                .formatted(region, Instant.now().plus(Duration.ofDays(2)))).andExpect(status().isCreated());

        // Provider down and nothing stored: simulated, clearly flagged, and no alert.
        Mockito.when(client.fetch(anyDouble(), anyDouble(), any()))
                .thenThrow(new IntegrationException("down", new RuntimeException("x")));
        get("/weather/regions/" + region, null).andExpect(jsonPath("$.simulated").value(true));
        get("/notifications", ana).andExpect(jsonPath("$.unread").value(0));

        Mockito.reset(client);
        Mockito.when(client.fetch(anyDouble(), anyDouble(), any())).thenReturn(new WeatherClient.Report(
                -5, 60, 80, "Snow", List.of(new DailyForecast(LocalDate.now(), -9, -3, 110, 80, "Snow", WarningLevel.RED)), false));
        jdbc.update("delete from region_weather_status where region_id = ?", region);
        get("/weather/regions/" + region, null).andExpect(jsonPath("$.warningLevel").value("RED"))
                .andExpect(jsonPath("$.simulated").value(false));
        get("/notifications", ana).andExpect(jsonPath("$.page.items[0].type").value("WEATHER_WARNING"));
    }
}
