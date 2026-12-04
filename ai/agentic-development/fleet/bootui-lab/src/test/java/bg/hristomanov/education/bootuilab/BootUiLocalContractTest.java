package bg.hristomanov.education.bootuilab;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import java.net.http.HttpResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class BootUiLocalContractTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test void defaultProfileKeepsDiagnosticApiOff() throws Exception {
        try (ConfigurableApplicationContext context = start("default", "OFF")) {
            assertEquals(200, Probe.get(port(context), "/sample").statusCode());
            assertEquals(404, Probe.get(port(context), "/bootui/api/health").statusCode());
        }
    }

    @Test void prodProfileKeepsDiagnosticApiOff() throws Exception {
        try (ConfigurableApplicationContext context = start("prod", "OFF")) {
            assertEquals(200, Probe.get(port(context), "/sample").statusCode());
            assertEquals(404, Probe.get(port(context), "/bootui/api/health").statusCode());
        }
    }

    @Test void devProfileReadsHealthButMcpRemainsDisabled() throws Exception {
        try (ConfigurableApplicationContext context = start("dev", "OFF")) {
            HttpResponse<String> health = Probe.get(port(context), "/bootui/api/health");
            assertEquals(200, health.statusCode());
            assertTrue(JSON.readTree(health.body()).isObject());
            HttpResponse<String> response = Probe.post(port(context), "/bootui/api/mcp",
                    "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}");
            assertEquals(200, response.statusCode());
            JsonNode error = JSON.readTree(response.body()).get("error");
            assertNotNull(error, "Disabled MCP must not advertise tools as a success");
            assertTrue(error.toString().toLowerCase(java.util.Locale.ROOT).contains("disabled"));
        }
    }

    @Test void explicitLocalMcpOptInListsToolsWithoutModelCalls() throws Exception {
        try (ConfigurableApplicationContext context = start("dev", "ON")) {
            int port = port(context);
            HttpResponse<String> response = Probe.post(port, "/bootui/api/mcp",
                    "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}");
            assertEquals(200, response.statusCode());
            JsonNode tools = JSON.readTree(response.body()).path("result").path("tools");
            assertTrue(tools.isArray());
            boolean health = false;
            for (JsonNode tool : tools) {
                if ("get_health".equals(tool.path("name").asString())) health = true;
            }
            assertTrue(health, "Expected upstream read tool");
            assertEquals("true", context.getEnvironment().getProperty("bootui.read-only"));
        }
    }

    @Test void readOnlyCannotToggleMcpThroughRuntimeAction() throws Exception {
        try (ConfigurableApplicationContext context = start("dev", "OFF")) {
            int port = port(context);
            HttpResponse<String> denied = Probe.post(port, "/bootui/api/mcp-server/toggle", "{\"enabled\":true}");
            assertTrue(denied.statusCode() >= 400 && denied.statusCode() < 500,
                    "Expected read-only action refusal: " + denied.statusCode());
            HttpResponse<String> status = Probe.get(port, "/bootui/api/mcp-server");
            assertEquals(200, status.statusCode());
            assertFalse(JSON.readTree(status.body()).path("enabled").asBoolean());
            assertTrue(JSON.readTree(status.body()).has("enabled"));
        }
    }

    private ConfigurableApplicationContext start(String profile, String mcp) {
        SpringApplicationBuilder builder = new SpringApplicationBuilder(DiagnosticsApplication.class)
                .profiles(profile);
        if ("ON".equals(mcp)) {
            return builder.run("--server.port=0", "--bootui.mcp.enabled=ON", "--spring.main.banner-mode=off");
        }
        // Exercise the actual checked-in OFF setting, not a command-line OFF override.
        return builder.run("--server.port=0", "--spring.main.banner-mode=off");
    }

    private int port(ConfigurableApplicationContext context) {
        return ((WebServerApplicationContext) context).getWebServer().getPort();
    }
}
