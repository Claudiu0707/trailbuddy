package ro.trailbuddy;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import ro.trailbuddy.entity.WarningLevel;
import ro.trailbuddy.integration.OverpassParser;
import ro.trailbuddy.integration.WarningCalculator;
import ro.trailbuddy.service.Geo;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.*;

/** Pure logic, no Spring. */
class UnitTest {
    static final Coordinate[] LINE = {new Coordinate(25, 45), new Coordinate(25, 45.1), new Coordinate(25.1, 45.1)};

    @Test
    void geodesicLengthAndPositions() {
        assertThat(Geo.lengthKm(LINE)).isCloseTo(11.12 + 7.85, within(0.05));
        assertThat(Geo.fractionAlong(LINE, new Coordinate(25, 45))).isZero();
        assertThat(Geo.fractionAlong(LINE, new Coordinate(25.1, 45.1))).isCloseTo(1, within(1e-9));
        assertThat(Geo.fractionAlong(LINE, new Coordinate(25.01, 45.05))).isCloseTo(5.56 / 18.97, within(0.01));
        assertThat(Geo.sample(LINE, 5)).hasSize(5).first().isEqualTo(LINE[0]);
        assertThat(Geo.sample(LINE, 5).getLast().distance(LINE[2])).isLessThan(1e-9);
    }

    @Test
    void warningThresholds() {
        assertThat(WarningCalculator.level(30, 5, 90, false, false)).isEqualTo(WarningLevel.NONE);
        assertThat(WarningCalculator.level(50, 5, 0, false, false)).isEqualTo(WarningLevel.YELLOW);
        assertThat(WarningCalculator.level(20, 5, 80, true, false)).isEqualTo(WarningLevel.ORANGE);
        assertThat(WarningCalculator.level(100, 5, 0, false, false)).isEqualTo(WarningLevel.RED);
    }

    @Test
    void truncatedOverpassResponseKeepsCompleteRoutes() throws Exception {
        String complete = """
                {"elements":[{"type":"relation","id":1,"tags":{"name":"A"},"members":[
                 {"type":"way","geometry":[{"lat":45,"lon":25},{"lat":45.01,"lon":25}]}]},
                """;
        assertThat(OverpassParser.parse(new ObjectMapper(), stream(complete + "{\"type\":\"relation\",\"id\":2,\"mem")))
                .extracting(r -> r.osmId()).containsExactly(1L);
        assertThatThrownBy(() -> OverpassParser.parse(new ObjectMapper(), stream("{\"elements\":[{\"ty")))
                .isInstanceOf(IOException.class);
    }

    @Test
    void droppedConnectionKeepsCompleteRoutes() throws Exception {
        String complete = "{\"elements\":[{\"type\":\"relation\",\"id\":1,\"tags\":{\"name\":\"A\"},\"members\":["
                + "{\"type\":\"way\",\"geometry\":[{\"lat\":45,\"lon\":25},{\"lat\":45.01,\"lon\":25}]}]},";
        InputStream broken = new InputStream() {
            private final InputStream start = stream(complete);

            @Override
            public int read() throws IOException {
                int b = start.read();
                if (b < 0) {
                    throw new IOException("connection reset");
                }
                return b;
            }
        };
        assertThat(OverpassParser.parse(new ObjectMapper(), broken)).hasSize(1);
    }

    private static ByteArrayInputStream stream(String s) {
        return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));
    }
}
