package org.phoebus.channelfinder.api.v0;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.phoebus.channelfinder.api.v0.ApiJson.array;
import static org.phoebus.channelfinder.api.v0.ApiJson.channel;
import static org.phoebus.channelfinder.api.v0.ApiJson.names;
import static org.phoebus.channelfinder.api.v0.ApiJson.tag;
import static org.phoebus.channelfinder.api.v0.ApiJson.tagNames;
import static org.phoebus.channelfinder.api.v0.ApiJson.withChannels;
import static org.phoebus.channelfinder.api.v0.ApiJson.withTags;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junitpioneer.jupiter.ExpectedToFail;
import org.opentest4j.AssertionFailedError;
import tools.jackson.databind.node.ObjectNode;

/**
 * Tests the tag endpoints: the exclusive PUT, the merging POST, rename and single-channel writes,
 * as {@code src/site/sphinx/api.rst} documents them.
 */
class TagApiIT extends ApiTestBase {

  @BeforeEach
  void createChannels() {
    createTags("admin", "archived", "beam");
    putChannels(
        withTags(channel("ch1", "admin"), tag("archived", "admin"), tag("beam", "admin")),
        withTags(channel("ch2", "admin"), tag("archived", "admin")),
        channel("ch3", "admin"));
  }

  /** A tag body that adds the tag to each named channel. */
  private static String onChannels(String name, String... channelNames) {
    ObjectNode[] channels = new ObjectNode[channelNames.length];
    for (int i = 0; i < channelNames.length; i++) {
      channels[i] = withTags(channel(channelNames[i], "admin"), tag(name, "admin"));
    }
    return withChannels(tag(name, "admin"), channels).toString();
  }

  private List<String> channelsWith(String tag) {
    return names(cf.get("/resources/channels?~tag=" + tag).json());
  }

  private void tagCh3WithUpperCaseBeam() {
    createTags("admin", "BEAM");
    assertEquals(200, cf.put("/resources/tags/BEAM/ch3", "", ApiClient.ADMIN).status());
  }

  @Test
  void getListsTheChannelsThatHaveTheTag() {
    ApiClient.Response response = cf.get("/resources/tags/beam");

    assertEquals(200, response.status());
    assertEquals(List.of("ch1"), names(response.json().get("channels")));
    assertEquals(
        0, cf.get("/resources/tags/beam?withChannels=false").json().get("channels").size());
  }

  @Test
  void putWithChannelsTagsThoseChannels() {
    assertEquals(
        200, cf.put("/resources/tags/beam", onChannels("beam", "ch3"), ApiClient.ADMIN).status());

    assertEquals(List.of("ch3"), channelsWith("beam"));
  }

  @Test
  void putIsExclusiveAndUntagsChannelsNotInThePayload() {
    cf.put("/resources/tags/archived", onChannels("archived", "ch3"), ApiClient.ADMIN);

    assertEquals(List.of("ch3"), channelsWith("archived"));
    assertEquals(List.of("beam"), tagNames(cf.get("/resources/channels/ch1").json()));
  }

  @Test
  void putWithoutChannelsUntagsEveryChannel() {
    // A PUT of the definition alone untags every channel. api.rst documents this, because the PUT
    // sets the tag exclusively on the channels in the payload. It is still worth a test, because a
    // PUT that only means to create the definition is easy to send.
    cf.put("/resources/tags/archived", tag("archived", "admin").toString(), ApiClient.ADMIN);

    assertEquals(200, cf.get("/resources/tags/archived").status());
    assertEquals(List.of(), channelsWith("archived"));
  }

  @Test
  void batchPutCreatesEachDefinition() {
    String tags = array(tag("alarm", "admin"), tag("vacuum", "admin")).toString();

    assertEquals(200, cf.put("/resources/tags", tags, ApiClient.ADMIN).status());
    assertEquals(
        List.of("alarm", "archived", "beam", "vacuum"), names(cf.get("/resources/tags").json()));
  }

  @ParameterizedTest
  @ValueSource(strings = {"PUT", "POST"})
  void batchWriteWithATagThatCannotBeWrittenReportsAnError(String method) {
    // The owner is longer than the 32766 bytes Elasticsearch accepts for a keyword term.
    String tags = array(tag("alarm", "admin"), tag("vacuum", "x".repeat(40_000))).toString();

    ApiClient.Response response =
        method.equals("PUT")
            ? cf.put("/resources/tags", tags, ApiClient.ADMIN)
            : cf.post("/resources/tags", tags, ApiClient.ADMIN);

    assertNotEquals(200, response.status());
    assertEquals("Failed to index tags [vacuum]", response.json().get("detail").asString());
    assertEquals(List.of("alarm", "archived", "beam"), names(cf.get("/resources/tags").json()));
  }

  @Test
  void postWithChannelsMergesAndKeepsTheOtherChannels() {
    assertEquals(
        200, cf.post("/resources/tags/beam", onChannels("beam", "ch3"), ApiClient.ADMIN).status());

    assertEquals(List.of("ch1", "ch3"), channelsWith("beam"));
  }

  @Test
  void postWithoutChannelsCreatesAMissingDefinition() {
    assertEquals(
        200,
        cf.post("/resources/tags/alarm", tag("alarm", "admin").toString(), ApiClient.ADMIN)
            .status());
    assertEquals(200, cf.get("/resources/tags/alarm").status());
  }

  @Test
  void batchPostKeepsTheExistingOwner() {
    String tags = array(tag("archived", "newOwner")).toString();

    assertEquals(200, cf.post("/resources/tags", tags, ApiClient.ADMIN).status());
    assertEquals("admin", cf.get("/resources/tags/archived").json().get("owner").asString());
  }

  @Test
  @Tag("known-defect")
  @ExpectedToFail(
      value = "a batch with a tag without a name gives 500, although the mistake is the client's",
      withExceptions = AssertionFailedError.class)
  void batchWithATagWithoutANameIsRejectedWith400() {
    String withoutName = "[" + tag("new", "admin") + ",{\"owner\":\"admin\"}]";
    String withEmptyName = "[" + tag("new", "admin") + ",{\"name\":\"\",\"owner\":\"admin\"}]";

    // today: both return 500
    assertEquals(400, cf.put("/resources/tags", withoutName, ApiClient.ADMIN).status());
    assertEquals(400, cf.put("/resources/tags", withEmptyName, ApiClient.ADMIN).status());
    assertEquals(404, cf.get("/resources/tags/new").status());
  }

  @Test
  @Tag("known-defect")
  @ExpectedToFail(
      value =
          "a tag that lists a missing channel gives 404, although the tag in the path is not what"
              + " is missing",
      withExceptions = AssertionFailedError.class)
  void writeWithAMissingChannelIsRejectedWith400() {
    String body = onChannels("new", "ch1", "missing");

    // today: both return 404
    assertEquals(400, cf.put("/resources/tags/new", body, ApiClient.ADMIN).status());
    assertEquals(400, cf.post("/resources/tags/new", body, ApiClient.ADMIN).status());
    assertEquals(404, cf.get("/resources/tags/new").status());
  }

  @Test
  void postWithANewNameRenamesTheTagEverywhere() {
    assertEquals(
        200,
        cf.post("/resources/tags/archived", tag("saved", "admin").toString(), ApiClient.ADMIN)
            .status());

    assertEquals(404, cf.get("/resources/tags/archived").status());
    assertEquals(List.of("ch1", "ch2"), channelsWith("saved"));
    assertEquals(List.of(), channelsWith("archived"));
  }

  @Test
  void putOnASingleChannelAddsTheTag() {
    assertEquals(200, cf.put("/resources/tags/beam/ch3", "", ApiClient.ADMIN).status());

    assertEquals(List.of("ch1", "ch3"), channelsWith("beam"));
    assertEquals(404, cf.put("/resources/tags/beam/missing", "", ApiClient.ADMIN).status());
  }

  @Test
  void deleteRemovesTheDefinitionAndUntagsEveryChannel() {
    assertEquals(200, cf.delete("/resources/tags/archived", ApiClient.ADMIN).status());

    assertEquals(404, cf.get("/resources/tags/archived").status());
    assertEquals(List.of("beam"), tagNames(cf.get("/resources/channels/ch1").json()));
    assertEquals(List.of(), tagNames(cf.get("/resources/channels/ch2").json()));
  }

  @Test
  void deleteFromASingleChannelLeavesTheOthers() {
    assertEquals(200, cf.delete("/resources/tags/archived/ch1", ApiClient.ADMIN).status());

    assertEquals(List.of("ch2"), channelsWith("archived"));
  }

  @Test
  void getOfANameThatDiffersOnlyInCaseIsNotFound() {
    assertEquals(404, cf.get("/resources/tags/BEAM").status());
  }

  @Test
  void getListsOnlyTheChannelsWithTheExactName() {
    tagCh3WithUpperCaseBeam();

    assertEquals(List.of("ch1"), names(cf.get("/resources/tags/beam").json().get("channels")));
  }

  @Test
  void putLeavesATagThatDiffersOnlyInCase() {
    tagCh3WithUpperCaseBeam();

    cf.put("/resources/tags/beam", tag("beam", "admin").toString(), ApiClient.ADMIN);

    assertEquals(List.of("BEAM"), tagNames(cf.get("/resources/channels/ch3").json()));
  }

  @Test
  void postThatOnlyChangesTheCaseOfTheNameRenames() {
    assertEquals(
        200,
        cf.post("/resources/tags/beam", tag("BEAM", "admin").toString(), ApiClient.ADMIN).status());

    assertEquals(List.of("BEAM", "archived"), names(cf.get("/resources/tags").json()));
    assertEquals(
        List.of("BEAM", "archived"),
        tagNames(cf.get("/resources/channels/ch1").json()).stream().sorted().toList());
  }

  @Test
  void postWithANewNameLeavesATagThatDiffersOnlyInCase() {
    tagCh3WithUpperCaseBeam();

    cf.post("/resources/tags/beam", tag("saved", "admin").toString(), ApiClient.ADMIN);

    assertEquals(List.of("BEAM"), tagNames(cf.get("/resources/channels/ch3").json()));
  }

  @Test
  void deleteLeavesATagThatDiffersOnlyInCase() {
    tagCh3WithUpperCaseBeam();

    assertEquals(200, cf.delete("/resources/tags/beam", ApiClient.ADMIN).status());

    assertEquals(List.of("BEAM"), tagNames(cf.get("/resources/channels/ch3").json()));
  }

  @Test
  void nameWithAWildcardIsNotAPattern() {
    createTags("admin", "a*", "ab");
    assertEquals(200, cf.put("/resources/tags/a*/ch1", "", ApiClient.ADMIN).status());
    assertEquals(200, cf.put("/resources/tags/ab/ch3", "", ApiClient.ADMIN).status());

    assertEquals(List.of("ch1"), names(cf.get("/resources/tags/a*").json().get("channels")));
    assertEquals(200, cf.delete("/resources/tags/a*", ApiClient.ADMIN).status());
    assertEquals(List.of("ab"), tagNames(cf.get("/resources/channels/ch3").json()));
  }

  @Test
  void singleChannelWritesOfANameThatDiffersOnlyInCaseAreNotFound() {
    assertEquals(404, cf.put("/resources/tags/BEAM/ch3", "", ApiClient.ADMIN).status());
    assertEquals(404, cf.delete("/resources/tags/BEAM/ch1", ApiClient.ADMIN).status());
    assertEquals(404, cf.put("/resources/tags/beam/CH3", "", ApiClient.ADMIN).status());
    assertEquals(404, cf.delete("/resources/tags/beam/CH1", ApiClient.ADMIN).status());

    assertEquals(List.of("ch1"), channelsWith("beam"));
  }
}
