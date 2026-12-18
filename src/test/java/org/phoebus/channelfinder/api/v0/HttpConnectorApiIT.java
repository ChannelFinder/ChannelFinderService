package org.phoebus.channelfinder.api.v0;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.phoebus.channelfinder.api.v0.ApiJson.channel;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.IntStream;
import org.apache.catalina.connector.Connector;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.tomcat.TomcatWebServer;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.node.ObjectNode;

/** Tests the plain HTTP connector that the service opens next to the main one. */
@TestPropertySource(properties = {"server.http.enable=true", "server.http.port=0"})
class HttpConnectorApiIT extends ApiTestBase {

  @Autowired ServletWebServerApplicationContext context;

  private int httpPort() {
    TomcatWebServer server = (TomcatWebServer) context.getWebServer();
    return Arrays.stream(server.getTomcat().getService().findConnectors())
        .mapToInt(Connector::getLocalPort)
        .filter(localPort -> localPort != port)
        .findFirst()
        .orElseThrow();
  }

  @Test
  void compressesWhenTheClientAcceptsIt() throws IOException, InterruptedException {
    // Enough channels to get above `server.compression.min-response-size`
    putChannels(
        IntStream.range(0, 50)
            .mapToObj(i -> channel("ch" + i, "admin"))
            .toArray(ObjectNode[]::new));
    HttpRequest request =
        HttpRequest.newBuilder(
                URI.create("http://localhost:" + httpPort() + ROOT + "/resources/channels"))
            .header("Accept-Encoding", "gzip")
            .build();

    HttpResponse<Void> response;
    try (HttpClient client = HttpClient.newHttpClient()) {
      response = client.send(request, BodyHandlers.discarding());
    }

    assertEquals(200, response.statusCode());
    assertEquals(Optional.of("gzip"), response.headers().firstValue("Content-Encoding"));
  }
}
