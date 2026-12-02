package org.phoebus.channelfinder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.phoebus.channelfinder.configuration.ElasticConfig;
import org.phoebus.channelfinder.entity.Channel;
import org.phoebus.channelfinder.entity.Property;
import org.phoebus.channelfinder.entity.PropertyValueResult;
import org.phoebus.channelfinder.entity.Tag;
import org.phoebus.channelfinder.repository.ChannelRepository;
import org.phoebus.channelfinder.repository.PropertyRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.server.ResponseStatusException;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@WebMvcTest(PropertyRepository.class)
@TestPropertySource(value = "classpath:application_test.properties")
@ContextConfiguration(classes = {PropertyRepository.class, ElasticConfig.class})
class PropertyRepositoryIT extends ElasticsearchTestBase {
  public static final String TEST_PROPERTY_NAME = "testProperty";

  @Autowired ElasticConfig esService;

  @Autowired PropertyRepository propertyRepository;

  @Autowired ChannelRepository channelRepository;

  @AfterAll
  void tearDown() throws IOException {
    ElasticConfigIT.teardown(esService);
  }

  /** index a single property */
  @Test
  void indexXmlProperty() {
    Property testProperty = new Property(TEST_PROPERTY_NAME, "testOwner");

    Property createdProperty = propertyRepository.index(testProperty);
    // verify the property was created as expected
    Assertions.assertEquals(testProperty, createdProperty, "Failed to create the property");
  }

  /** index multiple properties */
  @Test
  void indexXmlProperties() {
    Property testProperty = new Property(TEST_PROPERTY_NAME, "testOwner");
    Property testProperty1 = new Property(TEST_PROPERTY_NAME + 1, "testOwner1");
    List<Property> testProperties = Arrays.asList(testProperty, testProperty1);

    Iterable<Property> createdProperties = propertyRepository.indexAll(testProperties);
    // verify the properties were created as expected
    Assertions.assertIterableEquals(
        testProperties, createdProperties, "Failed to create the list of properties");
  }

  /** save a single property */
  @Test
  void saveXmlProperty() {
    Property testProperty = new Property(TEST_PROPERTY_NAME, "testOwner");
    Property updateTestProperty = new Property(TEST_PROPERTY_NAME, "updateTestOwner");
    Property updateTestProperty1 = new Property(TEST_PROPERTY_NAME + 1, "updateTestOwner1");

    Property createdProperty = propertyRepository.index(testProperty);
    Property updatedTestProperty = propertyRepository.save(updateTestProperty);
    // verify the property was updated as expected
    Assertions.assertEquals(
        updateTestProperty,
        updatedTestProperty,
        "Failed to update the property with the same name");

    Property updatedTestProperty1 =
        propertyRepository.save(TEST_PROPERTY_NAME, updateTestProperty1);
    // verify the property was updated as expected
    Assertions.assertEquals(
        updateTestProperty1,
        updatedTestProperty1,
        "Failed to update the property with a different name");
  }

  /** save multiple properties */
  @Test
  void saveXmlProperties() {
    Property testProperty = new Property(TEST_PROPERTY_NAME, "testOwner");
    Property updateTestProperty = new Property(TEST_PROPERTY_NAME, "updateTestOwner");
    Property testProperty1 = new Property(TEST_PROPERTY_NAME + 1, "testOwner1");
    Property updateTestProperty1 = new Property(TEST_PROPERTY_NAME + 1, "updateTestOwner1");
    List<Property> testProperties = Arrays.asList(testProperty, testProperty1);
    List<Property> updateTestProperties = Arrays.asList(updateTestProperty, updateTestProperty1);

    Iterable<Property> createdProperties = propertyRepository.indexAll(testProperties);
    Iterable<Property> updatedTestProperties = propertyRepository.saveAll(updateTestProperties);
    // verify the properties were updated as expected
    Assertions.assertIterableEquals(
        updateTestProperties, updatedTestProperties, "Failed to update the properties");
  }

  /** find a single property */
  @Test
  void findXmlProperty() {
    Property testProperty = new Property(TEST_PROPERTY_NAME, "testOwner");

    Optional<Property> notFoundProperty = propertyRepository.findById(testProperty.getName());
    // verify the property was not found as expected
    Assertions.assertTrue(
        notFoundProperty.isEmpty(),
        "Found the property " + testProperty.getName() + " which should not exist.");

    Property createdProperty = propertyRepository.index(testProperty);

    Optional<Property> foundProperty = propertyRepository.findById(createdProperty.getName());
    // verify the property was found as expected
    Assertions.assertEquals(createdProperty, foundProperty.get(), "Failed to find the property");

    testProperty.setValue("test");
    Channel channel =
        new Channel("testChannel", "testOwner", Arrays.asList(testProperty), new ArrayList<Tag>());
    Channel createdChannel = channelRepository.index(channel);

    foundProperty = propertyRepository.findById(createdProperty.getName(), true);
    createdProperty.setChannels(Arrays.asList(channel));
    // verify the property was found as expected
    Property expectedProperty = new Property(createdProperty.getName(), createdProperty.getOwner());
    expectedProperty.setChannels(Arrays.asList(createdChannel));
    Assertions.assertEquals(expectedProperty, foundProperty.get(), "Failed to find the property");
  }

  /** check if a property exists */
  @Test
  void testPropertyExists() {

    // check that non existing property returns false
    Assertions.assertFalse(
        propertyRepository.existsById("no-property"),
        "Failed to check the non existing property :" + "no-property");

    Property testProperty = new Property(TEST_PROPERTY_NAME, "testOwner");
    Assertions.assertFalse(
        propertyRepository.existsById(testProperty.getName()),
        "Test property " + testProperty.getName() + " already exists");
    Property createdProperty = propertyRepository.index(testProperty);

    // verify the property exists as expected
    Assertions.assertTrue(
        propertyRepository.existsById(testProperty.getName()),
        "Failed to check the existance of " + testProperty.getName());
  }

  /** find all properties */
  @Test
  void findAllXmlProperties() {
    Property testProperty = new Property(TEST_PROPERTY_NAME, "testOwner");
    Property testProperty1 = new Property(TEST_PROPERTY_NAME + 1, "testOwner1");
    List<Property> testProperties = Arrays.asList(testProperty, testProperty1);

    try {
      Set<Property> createdProperties = new HashSet<>(propertyRepository.indexAll(testProperties));
      Set<Property> listedProperties =
          StreamSupport.stream(propertyRepository.findAll().spliterator(), false)
              .collect(Collectors.toSet());
      // verify the properties were listed as expected
      Assertions.assertEquals(
          createdProperties, listedProperties, "Failed to list all created properties");
    } catch (Exception e) {
      Assertions.fail(e);
    }
  }

  /** find all properties */
  @Test
  void countXmlProperties() {
    Property testProperty = new Property(TEST_PROPERTY_NAME, "testOwner");
    Property testProperty1 = new Property(TEST_PROPERTY_NAME + 1, "testOwner1");
    List<Property> testProperties = Arrays.asList(testProperty, testProperty1);

    try {
      Set<Property> createdProperties = new HashSet<>(propertyRepository.indexAll(testProperties));
      long listedPropertiesCount = propertyRepository.count();
      // verify the properties were listed as expected
      Assertions.assertEquals(
          createdProperties.size(),
          listedPropertiesCount,
          "Failed to count all created properties");
    } catch (Exception e) {
      Assertions.fail(e);
    }
  }

  /** find multiple properties */
  @Test
  void findXmlProperties() {
    Property testProperty = new Property(TEST_PROPERTY_NAME, "testOwner");
    Property testProperty1 = new Property(TEST_PROPERTY_NAME + 1, "testOwner1");
    List<Property> testProperties = Arrays.asList(testProperty, testProperty1);
    List<String> propertyNames = Arrays.asList(testProperty.getName(), testProperty1.getName());
    Iterable<Property> notFoundProperties = null;
    Iterable<Property> foundProperties = null;

    try {
      notFoundProperties = propertyRepository.findAllById(propertyNames);
    } catch (ResponseStatusException e) {
    } finally {
      // verify the properties were not found as expected
      Assertions.assertNotEquals(testProperties, notFoundProperties, "Found the properties");
    }

    Iterable<Property> createdProperties = propertyRepository.indexAll(testProperties);

    try {
      foundProperties = propertyRepository.findAllById(propertyNames);
    } catch (ResponseStatusException e) {
    } finally {
      // verify the properties were found as expected
      Assertions.assertEquals(createdProperties, foundProperties, "Failed to find the properties");
    }
  }

  /** delete a single property */
  @Test
  void deleteXmlProperty() {
    Property testProperty = new Property(TEST_PROPERTY_NAME, "testOwner");
    Optional<Property> notFoundProperty = propertyRepository.findById(testProperty.getName());
    Property createdProperty = propertyRepository.index(testProperty);
    createdProperty.setValue("testValue");
    Channel channel = new Channel("testChannel", "testOwner", Arrays.asList(createdProperty), null);

    Channel createdChannel = channelRepository.index(channel);
    propertyRepository.deleteById(createdProperty.getName());
    // verify the property was deleted as expected
    Assertions.assertTrue(
        propertyRepository.findById(testProperty.getName()).isEmpty(), "Failed to delete property");

    Channel foundChannel = channelRepository.findById("testChannel").get();
    // verify the property was deleted from channels as expected
    Assertions.assertTrue(
        foundChannel.getProperties().isEmpty(), "Failed to remove property from channel");

    MultiValueMap<String, String> params = new LinkedMultiValueMap<String, String>();
    params.add(TEST_PROPERTY_NAME, "*");
    List<Channel> chans = channelRepository.search(params).channels();
    // verify the property was deleted from channels as expected
    Assertions.assertTrue(chans.isEmpty(), "Failed to remove property from channel");
  }

  /** index channels with values b, a, b, c for the test property, and z for another property */
  private void indexChannelsWithValues() {
    propertyRepository.index(new Property(TEST_PROPERTY_NAME, "testOwner"));
    List<Channel> channels = new ArrayList<>();
    String[] values = {"b", "a", "b", "c"};
    for (int i = 0; i < values.length; i++) {
      channels.add(
          new Channel(
              "testChannel" + i,
              "testOwner",
              List.of(new Property(TEST_PROPERTY_NAME, "testOwner", values[i])),
              new ArrayList<>()));
    }
    channels.add(
        new Channel(
            "testChannelOther",
            "testOwner",
            List.of(new Property(TEST_PROPERTY_NAME + 1, "testOwner", "z")),
            new ArrayList<>()));
    channelRepository.indexAll(channels);
  }

  /** list the distinct values of a property */
  @Test
  void findPropertyValues() {
    indexChannelsWithValues();

    PropertyValueResult expected =
        new PropertyValueResult(List.of(value("a", 1), value("b", 2), value("c", 1)), "c", 4);
    Assertions.assertEquals(
        expected, propertyRepository.findPropertyValues(TEST_PROPERTY_NAME, null, null));
    // the property name is matched case-insensitively
    Assertions.assertEquals(
        expected,
        propertyRepository.findPropertyValues(TEST_PROPERTY_NAME.toUpperCase(), null, null));
  }

  /** page through the values of a property */
  @Test
  void findPropertyValuesPaged() {
    indexChannelsWithValues();

    Assertions.assertEquals(
        new PropertyValueResult(List.of(value("a", 1), value("b", 2)), "b", 4),
        propertyRepository.findPropertyValues(TEST_PROPERTY_NAME, 2, null));
    Assertions.assertEquals(
        new PropertyValueResult(List.of(value("c", 1)), "c", 4),
        propertyRepository.findPropertyValues(TEST_PROPERTY_NAME, 2, "b"));
    Assertions.assertEquals(
        new PropertyValueResult(List.of(), null, 4),
        propertyRepository.findPropertyValues(TEST_PROPERTY_NAME, 2, "c"));
  }

  /** a property that no channel uses has no values */
  @Test
  void findPropertyValuesUnused() {
    indexChannelsWithValues();

    Assertions.assertEquals(
        new PropertyValueResult(List.of(), null, 0),
        propertyRepository.findPropertyValues("unusedProperty", null, null));
  }

  private static PropertyValueResult.PropertyValue value(String value, long count) {
    return new PropertyValueResult.PropertyValue(value, count);
  }

  @AfterEach
  public void cleanup() {

    MultiValueMap<String, String> map = new LinkedMultiValueMap<>();
    map.set("~name", "*");
    channelRepository
        .search(map)
        .channels()
        .forEach(c -> channelRepository.deleteById(c.getName()));
    List.of(TEST_PROPERTY_NAME, TEST_PROPERTY_NAME + 1)
        .forEach(pName -> propertyRepository.deleteById(pName));
  }
}
