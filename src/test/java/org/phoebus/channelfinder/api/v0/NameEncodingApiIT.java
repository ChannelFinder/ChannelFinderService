package org.phoebus.channelfinder.api.v0;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.phoebus.channelfinder.api.v0.ApiJson.channel;
import static org.phoebus.channelfinder.api.v0.ApiJson.names;
import static org.phoebus.channelfinder.api.v0.ApiJson.property;
import static org.phoebus.channelfinder.api.v0.ApiJson.propertyValue;
import static org.phoebus.channelfinder.api.v0.ApiJson.tag;
import static org.phoebus.channelfinder.api.v0.ApiJson.tagNames;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Names that need percent-encoding, in every endpoint with a name in the path. */
class NameEncodingApiIT extends ApiTestBase {

  static Stream<String> namesToEncode() {
    return Stream.of(
        "a b", "a/b", "a//b", "a\\b", "a;b", "a%b", "a?b", "a#b", "a+b", "a*b", "a[0]", "a<b>",
        "a.b");
  }

  /** Percent-encode all but the unreserved characters. */
  private static String encoded(String name) {
    return URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
  }

  @ParameterizedTest
  @MethodSource("namesToEncode")
  void channelEndpointsTakeTheEncodedName(String name) {
    String path = "/resources/channels/" + encoded(name);
    String body = channel(name, "admin").toString();

    assertEquals(200, cf.put(path, body, ApiClient.ADMIN).status());
    assertEquals(name, cf.get(path).json().get("name").asString());
    assertEquals(200, cf.post(path, body, ApiClient.ADMIN).status());
    assertEquals(200, cf.delete(path, ApiClient.ADMIN).status());
    assertEquals(404, cf.get(path).status());
  }

  @ParameterizedTest
  @MethodSource("namesToEncode")
  void tagEndpointsTakeTheEncodedNames(String name) {
    putChannels(channel(name, "admin"));
    String path = "/resources/tags/" + encoded(name);
    String channelPath = "/resources/channels/" + encoded(name);

    assertEquals(200, cf.put(path, tag(name, "admin").toString(), ApiClient.ADMIN).status());
    assertEquals(name, cf.get(path).json().get("name").asString());
    assertEquals(200, cf.post(path, tag(name, "admin").toString(), ApiClient.ADMIN).status());
    assertEquals(200, cf.put(path + "/" + encoded(name), "", ApiClient.ADMIN).status());
    assertEquals(List.of(name), tagNames(cf.get(channelPath).json()));
    assertEquals(200, cf.delete(path + "/" + encoded(name), ApiClient.ADMIN).status());
    assertEquals(List.of(), tagNames(cf.get(channelPath).json()));
    assertEquals(200, cf.delete(path, ApiClient.ADMIN).status());
    assertEquals(404, cf.get(path).status());
  }

  @ParameterizedTest
  @MethodSource("namesToEncode")
  void propertyEndpointsTakeTheEncodedNames(String name) {
    putChannels(channel(name, "admin"));
    String path = "/resources/properties/" + encoded(name);
    String channelPath = "/resources/channels/" + encoded(name);
    String withValue = property(name, "admin", "v").toString();

    assertEquals(200, cf.put(path, property(name, "admin").toString(), ApiClient.ADMIN).status());
    assertEquals(name, cf.get(path).json().get("name").asString());
    assertEquals(200, cf.post(path, property(name, "admin").toString(), ApiClient.ADMIN).status());
    assertEquals(200, cf.put(path + "/" + encoded(name), withValue, ApiClient.ADMIN).status());
    assertEquals("v", propertyValue(cf.get(channelPath).json(), name));
    assertEquals(200, cf.delete(path + "/" + encoded(name), ApiClient.ADMIN).status());
    assertNull(propertyValue(cf.get(channelPath).json(), name));
    assertEquals(200, cf.delete(path, ApiClient.ADMIN).status());
    assertEquals(404, cf.get(path).status());
  }

  @Test
  void unencodedSemicolonIsRejectedWith400() {
    // Spring would read ";b" as a path parameter and act on channel "a"
    putChannels(channel("a", "admin"), channel("a;b", "admin"));

    assertEquals(400, cf.get("/resources/channels/a;b").status());
    assertEquals(400, cf.delete("/resources/channels/a;b", ApiClient.ADMIN).status());
    assertEquals(List.of("a", "a;b"), names(cf.get("/resources/channels").json()));
  }
}
