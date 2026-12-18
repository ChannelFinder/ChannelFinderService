package org.phoebus.channelfinder.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.util.ReflectionTestUtils.setField;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ElasticConfigTest {

  private final ElasticConfig config = new ElasticConfig();

  @BeforeEach
  void setDefaults() {
    setField(config, "host", "localhost");
    setField(config, "port", 9200);
    setField(config, "httpHostUrls", new String[] {"http://localhost:9200"});
    setField(config, "authorizationHeader", "");
    setField(config, "username", "");
    setField(config, "password", "");
  }

  @Test
  void acceptsSchemeLessHostUrls() throws Exception {
    setField(config, "httpHostUrls", new String[] {"es-node:9200", "https://es-node-2:9443"});
    try (var client = config.rest5Client()) {
      var nodes = client.getNodes();
      assertEquals("http://es-node:9200", nodes.get(0).getHost().toURI());
      assertEquals("https://es-node-2:9443", nodes.get(1).getHost().toURI());
    }
  }

  @Test
  void acceptsBareIpv6InLegacyHostProperty() throws Exception {
    setField(config, "host", "::1");
    setField(config, "port", 9201);
    try (var client = config.rest5Client()) {
      assertEquals("http://[::1]:9201", client.getNodes().getFirst().getHost().toURI());
    }
  }
}
