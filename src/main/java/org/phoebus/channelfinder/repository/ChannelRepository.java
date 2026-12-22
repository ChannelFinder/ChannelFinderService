package org.phoebus.channelfinder.repository;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import co.elastic.clients.elasticsearch._types.FieldSort;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.Refresh;
import co.elastic.clients.elasticsearch._types.Result;
import co.elastic.clients.elasticsearch._types.SortOptions;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.DisMaxQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.ExistsQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.IdsQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.NestedQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TermQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.WildcardQuery;
import co.elastic.clients.elasticsearch.core.BulkRequest;
import co.elastic.clients.elasticsearch.core.BulkResponse;
import co.elastic.clients.elasticsearch.core.CountRequest;
import co.elastic.clients.elasticsearch.core.CountResponse;
import co.elastic.clients.elasticsearch.core.DeleteResponse;
import co.elastic.clients.elasticsearch.core.ExistsRequest;
import co.elastic.clients.elasticsearch.core.GetResponse;
import co.elastic.clients.elasticsearch.core.IndexRequest;
import co.elastic.clients.elasticsearch.core.IndexResponse;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.bulk.BulkResponseItem;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.elasticsearch.indices.get_mapping.IndexMappingRecord;
import co.elastic.clients.json.JsonData;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.phoebus.channelfinder.common.TextUtil;
import org.phoebus.channelfinder.configuration.ElasticConfig;
import org.phoebus.channelfinder.configuration.LegacyApiProperties;
import org.phoebus.channelfinder.entity.Channel;
import org.phoebus.channelfinder.entity.Property;
import org.phoebus.channelfinder.entity.Scroll;
import org.phoebus.channelfinder.entity.SearchResult;
import org.phoebus.channelfinder.entity.Tag;
import org.phoebus.channelfinder.exceptions.BatchWriteException;
import org.phoebus.channelfinder.exceptions.ChannelValidationException;
import org.phoebus.channelfinder.exceptions.RepositoryException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

// Jackson 2 required by elasticsearch-java 8.x JacksonJsonpMapper — migrate with ES 9

@Repository
public class ChannelRepository implements CrudRepository<Channel, String> {

  private static final Logger logger = Logger.getLogger(ChannelRepository.class.getName());
  private static final String PROPERTY_NAME_FIELD = "properties.name";

  private final ElasticConfig esService;
  private final ElasticsearchClient client;
  private final String scrollResourceUri;

  @Value("${repository.chunk.size:10000}")
  private int chunkSize;

  /** Name in {@code _meta} of the channel mapping that says which query subfields it has. */
  private static final String QUERY_FIELDS_META = "cf_query_fields";

  /** Value of {@link #QUERY_FIELDS_META} from which the mapping has the lowercase subfields. */
  private static final int LOWERCASE_SUBFIELDS = 1;

  /** Suffix of the lowercase subfields: {@code name.lc}, {@code properties.value.lc}, ... */
  private static final String LOWERCASE_SUBFIELD = ".lc";

  /** Value of {@link #QUERY_FIELDS_META} from which the mapping has {@code name.wc}. */
  private static final int NAME_WILDCARD_SUBFIELD = 2;

  private static final String NAME_FIELD = "name";

  /** The channel name as an Elasticsearch {@code wildcard} field. */
  private static final String NAME_WILDCARD_FIELD = "name.wc";

  /**
   * Whether to use the query subfields of the channel index: {@code auto} uses the ones that the
   * mapping of the index says it has, {@code true} uses all of them and {@code false} none.
   */
  @Value("${elasticsearch.channel.query_fields:auto}")
  private String queryFieldsMode = "auto";

  private volatile Integer queryFieldsVersion;

  public ChannelRepository(
      ElasticConfig esService,
      @Qualifier("indexClient") ElasticsearchClient client,
      LegacyApiProperties legacyApiProperties) {
    this.esService = esService;
    this.client = client;
    this.scrollResourceUri = legacyApiProperties.getServiceRoot() + "/resources/scroll";
  }

  // Object mapper to ignore properties we don't want to index
  final ObjectMapper objectMapper =
      new ObjectMapper()
          .addMixIn(Tag.class, Tag.OnlyTag.class)
          .addMixIn(Property.class, Property.OnlyProperty.class);

  private final ExecutorService executor =
      Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());

  /**
   * create a new channel using the given Channel
   *
   * @param channel - channel to be created
   * @return the created channel
   */
  @SuppressWarnings("unchecked")
  public Channel index(Channel channel) {
    try {
      IndexRequest request =
          IndexRequest.of(
              i ->
                  i.index(esService.getES_CHANNEL_INDEX())
                      .id(channel.getName())
                      .document(JsonData.of(channel, new JacksonJsonpMapper(objectMapper)))
                      .refresh(Refresh.True));
      IndexResponse response = client.index(request);
      // verify the creation of the tag
      if (response.result().equals(Result.Created) || response.result().equals(Result.Updated)) {
        logger.log(
            Level.CONFIG, () -> MessageFormat.format(TextUtil.CREATE_CHANNEL, channel.toLog()));
        return findById(channel.getName()).get();
      }
    } catch (ElasticsearchException | IOException e) {
      String message = MessageFormat.format(TextUtil.FAILED_TO_INDEX_CHANNEL, channel.toLog());
      logger.log(Level.SEVERE, message, e);
      throw new RepositoryException(message, e);
    }
    return null;
  }

  /**
   * create new channels using the given XmlChannels
   *
   * @param channels - channels to be created
   * @return the created channels
   */
  public List<Channel> indexAll(List<Channel> channels) {
    List<Future<List<Channel>>> futures = new ArrayList<>();
    List<String> refused = Collections.synchronizedList(new ArrayList<>());

    for (int i = 0; i < channels.size(); i += chunkSize) {
      List<Channel> chunk = channels.stream().skip(i).limit(chunkSize).toList();
      futures.add(
          executor.submit(
              () -> {
                BulkRequest.Builder br = new BulkRequest.Builder();
                for (Channel channel : chunk) {
                  br.operations(
                          op ->
                              op.index(
                                  idx ->
                                      idx.index(esService.getES_CHANNEL_INDEX())
                                          .id(channel.getName())
                                          .document(
                                              JsonData.of(
                                                  channel, new JacksonJsonpMapper(objectMapper)))))
                      .refresh(Refresh.True);
                }
                BulkResponse result;
                try {
                  result = client.bulk(br.build());
                } catch (IOException e) {
                  String message = MessageFormat.format(TextUtil.FAILED_TO_INDEX_CHANNELS, chunk);
                  logger.log(Level.SEVERE, message, e);
                  throw new RepositoryException(message, e);
                }
                return writtenOf(chunk, result, refused);
              }));
    }
    List<Channel> allIndexed = new ArrayList<>();
    for (Future<List<Channel>> future : futures) {
      try {
        allIndexed.addAll(future.get(10, TimeUnit.MINUTES));
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        logger.log(Level.SEVERE, "Bulk indexing failed", e);
      } catch (ExecutionException | TimeoutException e) {
        logger.log(Level.SEVERE, "Bulk indexing failed", e);
        throw new RepositoryException("Bulk indexing failed", e);
      }
    }
    requireNoneRefused(refused, allIndexed);
    return allIndexed;
  }

  /**
   * update/save channel using the given Channel
   *
   * @param channelName - name of channel to be saved
   * @param channel - channel to be saved
   * @return the updated/saved channel
   */
  public Channel save(String channelName, Channel channel) {
    try {
      IndexResponse response =
          client.index(
              i ->
                  i.index(esService.getES_CHANNEL_INDEX())
                      .id(channel.getName())
                      .document(JsonData.of(channel, new JacksonJsonpMapper(objectMapper)))
                      .refresh(Refresh.True));
      // verify the creation of the channel
      if (response.result().equals(Result.Created) || response.result().equals(Result.Updated)) {
        logger.log(
            Level.CONFIG, () -> MessageFormat.format(TextUtil.CREATE_CHANNEL, channel.toLog()));
        return findById(channel.getName()).get();
      }
    } catch (ElasticsearchException | IOException e) {
      String message = MessageFormat.format(TextUtil.FAILED_TO_INDEX_CHANNEL, channel.toLog());
      logger.log(Level.SEVERE, message, e);
      throw new RepositoryException(message, e);
    }
    return null;
  }

  /**
   * Saves the given channel entity. This method is required by the CrudRepository interface.
   *
   * @param channel the channel entity to save
   * @return the saved channel entity
   */
  @Override
  public Channel save(Channel channel) {
    return save(channel.getName(), channel);
  }

  /**
   * update/save channels using the given XmlChannels
   *
   * @param <S> extends Channel
   * @param channels - channels to be saved
   * @return the updated/saved channels
   */
  @SuppressWarnings("unchecked")
  @Override
  public <S extends Channel> Iterable<S> saveAll(Iterable<S> channels) {
    List<Future<List<Channel>>> futures = new ArrayList<>();
    List<String> refused = Collections.synchronizedList(new ArrayList<>());
    Set<Channel> channelList =
        StreamSupport.stream(channels.spliterator(), false)
            .collect(Collectors.toCollection(LinkedHashSet::new));

    for (int i = 0; i < channelList.size(); i += chunkSize) {
      List<Channel> chunk = channelList.stream().skip(i).limit(chunkSize).toList();
      // Create a list of all channel names
      Set<String> ids =
          chunk.stream().map(Channel::getName).collect(Collectors.toCollection(LinkedHashSet::new));
      Map<String, Channel> existingChannels =
          findAllById(ids).stream().collect(Collectors.toMap(Channel::getName, c -> c));

      futures.add(
          executor.submit(
              () -> {
                BulkRequest.Builder br = new BulkRequest.Builder();
                List<Channel> documents = new ArrayList<>();
                for (Channel channel : chunk) {
                  if (existingChannels.containsKey(channel.getName())) {
                    // merge with existing channel
                    Channel updatedChannel = existingChannels.get(channel.getName());
                    if (channel.getOwner() != null && !channel.getOwner().isEmpty())
                      updatedChannel.setOwner(channel.getOwner());
                    updatedChannel.addProperties(channel.getProperties());
                    updatedChannel.addTags(channel.getTags());
                    documents.add(updatedChannel);
                    br.operations(
                        op ->
                            op.index(
                                ch ->
                                    ch.index(esService.getES_CHANNEL_INDEX())
                                        .id(updatedChannel.getName())
                                        .document(
                                            JsonData.of(
                                                updatedChannel,
                                                new JacksonJsonpMapper(objectMapper)))));
                  } else {
                    documents.add(channel);
                    br.operations(
                        op ->
                            op.index(
                                ch ->
                                    ch.index(esService.getES_CHANNEL_INDEX())
                                        .id(channel.getName())
                                        .document(
                                            JsonData.of(
                                                channel, new JacksonJsonpMapper(objectMapper)))));
                  }
                }
                BulkResponse result;
                try {
                  result = client.bulk(br.refresh(Refresh.WaitFor).build());
                  if (!result.errors()) {
                    return findAllById(ids);
                  }
                } catch (IOException e) {
                  String message =
                      MessageFormat.format(TextUtil.FAILED_TO_INDEX_CHANNELS, channels);
                  logger.log(Level.SEVERE, message, e);
                  throw new RepositoryException(message, e);
                }
                return writtenOf(documents, result, refused);
              }));
    }

    List<Channel> allSaved = new ArrayList<>();
    for (Future<List<Channel>> future : futures) {
      try {
        allSaved.addAll(future.get());
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        logger.log(Level.SEVERE, "Bulk saving failed", e);
      } catch (ExecutionException e) {
        logger.log(Level.SEVERE, "Bulk saving failed", e);
        throw new RepositoryException("Bulk saving failed", e);
      }
    }
    requireNoneRefused(refused, allSaved);
    return (Iterable<S>) allSaved;
  }

  /**
   * Returns the channels that Elasticsearch wrote, and adds the names of those it refused to {@code
   * refused}.
   */
  private static List<Channel> writtenOf(
      List<Channel> sent, BulkResponse result, List<String> refused) {
    if (!result.errors()) {
      return sent;
    }
    logger.log(Level.SEVERE, TextUtil.BULK_HAD_ERRORS);
    Set<String> refusedHere = new HashSet<>();
    for (BulkResponseItem item : result.items()) {
      if (item.error() != null) {
        logger.log(Level.SEVERE, () -> item.error().reason());
        refusedHere.add(item.id());
        refused.add(item.id());
      }
    }
    return sent.stream().filter(c -> !refusedHere.contains(c.getName())).toList();
  }

  private static void requireNoneRefused(List<String> refused, List<Channel> written) {
    if (!refused.isEmpty()) {
      throw new BatchWriteException(TextUtil.FAILED_TO_INDEX_CHANNELS, refused, written);
    }
  }

  /**
   * find channel using the given channel id
   *
   * @param channelName - name of channel to be found
   * @return the found channel
   */
  @Override
  public Optional<Channel> findById(String channelName) {
    GetResponse<Channel> response;
    try {
      response =
          client.get(g -> g.index(esService.getES_CHANNEL_INDEX()).id(channelName), Channel.class);

      if (response.found()) {
        Channel channel = response.source();
        logger.log(
            Level.CONFIG, () -> MessageFormat.format(TextUtil.CHANNEL_FOUND, channel.getName()));
        return Optional.of(channel);
      } else {
        logger.log(
            Level.CONFIG, () -> MessageFormat.format(TextUtil.CHANNEL_NOT_FOUND, channelName));
        return Optional.empty();
      }
    } catch (ElasticsearchException | IOException e) {
      String message = MessageFormat.format(TextUtil.FAILED_TO_FIND_CHANNEL, channelName);
      logger.log(Level.SEVERE, message, e);
      throw new RepositoryException(message, e);
    }
  }

  /**
   * Find all channels with given ids
   *
   * @param channelIds - list of channel ids to verify exists
   * @return true if all the channel id's exist
   */
  public boolean existsByIds(List<String> channelIds) {
    try {
      List<String> ids =
          StreamSupport.stream(channelIds.spliterator(), false).collect(Collectors.toList());

      SearchRequest.Builder searchBuilder =
          new SearchRequest.Builder()
              .index(esService.getES_CHANNEL_INDEX())
              .query(IdsQuery.of(q -> q.values(ids))._toQuery())
              .size(esService.getES_QUERY_SIZE())
              .sort(SortOptions.of(s -> s.field(FieldSort.of(f -> f.field("name")))));
      SearchResponse<Channel> response = client.search(searchBuilder.build(), Channel.class);
      return new HashSet<>(
              response.hits().hits().stream()
                  .map(h -> h.source().getName())
                  .collect(Collectors.toList()))
          .containsAll(channelIds);
    } catch (ElasticsearchException | IOException e) {
      logger.log(Level.SEVERE, TextUtil.FAILED_TO_FIND_ALL_CHANNELS, e);
      throw new RepositoryException(TextUtil.FAILED_TO_FIND_ALL_CHANNELS, e);
    }
  }

  /**
   * Check is channel with name 'channelName' exists
   *
   * @param channelName
   * @return true if channel exists
   */
  @Override
  public boolean existsById(String channelName) {
    try {
      ExistsRequest.Builder builder = new ExistsRequest.Builder();
      builder.index(esService.getES_CHANNEL_INDEX()).id(channelName);
      return client.exists(builder.build()).value();
    } catch (ElasticsearchException | IOException e) {
      String message =
          MessageFormat.format(TextUtil.FAILED_TO_CHECK_IF_CHANNEL_EXISTS, channelName);
      logger.log(Level.SEVERE, message, e);
      throw new RepositoryException(message, e);
    }
  }

  /**
   * find all channels
   *
   * @return the found channels
   */
  @Override
  public Iterable<Channel> findAll() {
    throw new UnsupportedOperationException(TextUtil.FIND_ALL_CHANNELS_NOT_SUPPORTED);
  }

  /**
   * find channels using the given channels ids
   *
   * @param channelIds - ids of channels to be found
   * @return the found channels
   */
  @Override
  public List<Channel> findAllById(Iterable<String> channelIds) {
    try {
      List<String> ids = normalizeIds(channelIds);

      if (ids.isEmpty()) {
        return Collections.emptyList();
      }

      int lookupBatchSize = Math.clamp(chunkSize, 1, esService.getES_QUERY_SIZE());
      List<Channel> result = new ArrayList<>();

      for (int i = 0; i < ids.size(); i += lookupBatchSize) {
        List<String> chunk = ids.subList(i, Math.min(i + lookupBatchSize, ids.size()));
        SearchRequest.Builder searchBuilder =
            new SearchRequest.Builder()
                .index(esService.getES_CHANNEL_INDEX())
                .query(IdsQuery.of(q -> q.values(chunk))._toQuery())
                .size(chunk.size())
                .sort(SortOptions.of(s -> s.field(FieldSort.of(f -> f.field("name")))));
        SearchResponse<Channel> response = client.search(searchBuilder.build(), Channel.class);
        result.addAll(response.hits().hits().stream().map(Hit::source).toList());
      }

      return result;
    } catch (ElasticsearchException | IOException e) {
      logger.log(Level.SEVERE, TextUtil.FAILED_TO_FIND_ALL_CHANNELS, e);
      throw new RepositoryException(TextUtil.FAILED_TO_FIND_ALL_CHANNELS, e);
    }
  }

  @Override
  public long count() {
    return this.count(new LinkedMultiValueMap<>());
  }

  /**
   * delete the given channel by channel name
   *
   * @param channelName - channel to be deleted
   */
  @Override
  public void deleteById(String channelName) {
    try {
      DeleteResponse response =
          client.delete(
              i -> i.index(esService.getES_CHANNEL_INDEX()).id(channelName).refresh(Refresh.True));
      // verify the deletion of the channel
      if (response.result().equals(Result.Deleted)) {
        logger.log(Level.CONFIG, () -> MessageFormat.format(TextUtil.DELETE_CHANNEL, channelName));
      }
    } catch (ElasticsearchException | IOException e) {
      String message = MessageFormat.format(TextUtil.FAILED_TO_DELETE_CHANNEL, channelName);
      logger.log(Level.SEVERE, message, e);
      throw new RepositoryException(message, e);
    }
  }

  /**
   * delete the given channel
   *
   * @param channel - channel to be deleted
   */
  @Override
  public void delete(Channel channel) {
    deleteById(channel.getName());
  }

  @Override
  public void deleteAll(Iterable<? extends Channel> channels) {

    BulkRequest.Builder br = new BulkRequest.Builder();
    for (Channel channel : channels) {
      br.operations(
              op ->
                  op.delete(
                      idx -> idx.index(esService.getES_CHANNEL_INDEX()).id(channel.getName())))
          .refresh(Refresh.True);
    }
    try {
      BulkResponse result = client.bulk(br.build());
    } catch (IOException e) {
      logger.log(Level.WARNING, e.getMessage(), e);
    }
  }

  @Override
  public void deleteAll() {
    throw new UnsupportedOperationException(TextUtil.DELETE_ALL_NOT_SUPPORTED);
  }

  /**
   * Search for a list of channels based on their name, tags, and/or properties. Search parameters
   * ~name - The name of the channel ~tags - A list of comma separated values
   * ${propertyName}:${propertyValue} -
   *
   * <p>The query result is sorted based on the channel name ~size - The number of channels to be
   * returned ~from - The starting index of the channel list
   *
   * @param searchParameters channel search parameters
   * @return matching channels
   */
  public SearchResult search(MultiValueMap<String, String> searchParameters) {
    BuiltQuery builtQuery = getBuiltQuery(searchParameters);
    Integer finalSize = builtQuery.size;
    Integer finalFrom = builtQuery.from;

    requireNonNegativePaging(builtQuery, searchParameters);
    if (builtQuery.size + builtQuery.from > esService.getES_MAX_RESULT_WINDOW_SIZE()) {
      String message =
          MessageFormat.format(
              TextUtil.SEARCH_FAILED_CAUSE,
              searchParameters,
              "Max search window exceeded, use the " + scrollResourceUri + " api.");
      throw new ChannelValidationException(message);
    }

    try {
      SearchRequest.Builder searchBuilder = new SearchRequest.Builder();
      searchBuilder
          .index(esService.getES_CHANNEL_INDEX())
          .query(builtQuery.boolQuery.build()._toQuery())
          .from(finalFrom)
          .size(finalSize)
          .trackTotalHits(builder -> builder.enabled(builtQuery.trackTotalHits))
          .sort(SortOptions.of(o -> o.field(FieldSort.of(f -> f.field("name")))));
      builtQuery.searchAfter.ifPresent(s -> searchBuilder.searchAfter(FieldValue.of(s)));

      SearchResponse<Channel> response = client.search(searchBuilder.build(), Channel.class);

      List<Hit<Channel>> hits = response.hits().hits();
      long count = hits.size();
      if (builtQuery.trackTotalHits) {
        assert response.hits().total() != null;
        count = response.hits().total().value();
      }
      return new SearchResult(hits.stream().map(Hit::source).collect(Collectors.toList()), count);
    } catch (ElasticsearchException | IOException e) {
      String message =
          MessageFormat.format(TextUtil.SEARCH_FAILED_CAUSE, searchParameters, e.getMessage());
      logger.log(Level.SEVERE, message, e);
      throw new RepositoryException(message, e);
    }
  }

  private static void requireNonNegativePaging(
      BuiltQuery builtQuery, MultiValueMap<String, String> searchParameters) {
    if (builtQuery.size < 0 || builtQuery.from < 0) {
      String message =
          MessageFormat.format(
              TextUtil.SEARCH_FAILED_CAUSE, searchParameters, "~size and ~from cannot be negative");
      throw new ChannelValidationException(message);
    }
  }

  private BuiltQuery getBuiltQuery(MultiValueMap<String, String> searchParameters) {
    BoolQuery.Builder boolQuery = new BoolQuery.Builder();
    int size = esService.getES_QUERY_SIZE();
    int from = 0;
    boolean trackTotalHits = false;
    Optional<String> searchAfter = Optional.empty();
    String valueSplitPattern = "[|,;]";
    for (Map.Entry<String, List<String>> parameter : searchParameters.entrySet()) {
      String key = parameter.getKey().trim();
      boolean isNot = key.endsWith("!");
      if (isNot) {
        key = key.substring(0, key.length() - 1);
      }
      switch (key) {
        case "~name":
          addNameQuery(parameter, valueSplitPattern, isNot, boolQuery);
          break;
        case "~tag":
          addTagsQuery(parameter, valueSplitPattern, isNot, boolQuery);
          break;
        case "~size":
          size = parseCountParameter(parameter, size);
          break;
        case "~from":
          from = parseCountParameter(parameter, from);
          break;
        case "~search_after":
          searchAfter = parameter.getValue().stream().findFirst();
          break;

        case "~track_total_hits":
          trackTotalHits = isTrackTotalHits(parameter, trackTotalHits);
          break;
        default:
          boolQuery.must(calculatePropertiesQuery(parameter, valueSplitPattern, key, isNot));
          break;
      }
    }
    return new BuiltQuery(boolQuery, size, from, searchAfter, trackTotalHits);
  }

  private Query calculatePropertiesQuery(
      Map.Entry<String, List<String>> parameter,
      String valueSplitPattern,
      String key,
      boolean isNot) {
    List<Query> propertyQueries = new ArrayList<>();
    for (String value : parameter.getValue()) {
      for (String pattern : value.split(valueSplitPattern)) {
        BoolQuery bq;
        bq = calculatePropertyQuery(key, isNot, pattern);
        addPropertyQuery(isNot, pattern, propertyQueries, bq);
      }
    }
    if (isNot) {
      // The value has to differ from every given value, not only from one of them
      return BoolQuery.of(b -> b.must(propertyQueries))._toQuery();
    }
    return DisMaxQuery.of(d -> d.queries(propertyQueries))._toQuery();
  }

  private static void addPropertyQuery(
      boolean isNot, String pattern, List<Query> propertyQueries, BoolQuery bq) {
    if (isNot && pattern.trim().equals("*")) {

      propertyQueries.add(
          BoolQuery.of(
                  p ->
                      p.mustNot(
                          NestedQuery.of(n -> n.path("properties").query(bq._toQuery()))
                              ._toQuery()))
              ._toQuery());
    } else {

      propertyQueries.add(
          NestedQuery.of(n -> n.path("properties").query(bq._toQuery()))._toQuery());
    }
  }

  private BoolQuery calculatePropertyQuery(String key, boolean isNot, String pattern) {
    BoolQuery bq;
    if (isNot) {
      if (pattern.trim().equals("*")) {
        bq = BoolQuery.of(p -> p.must(getSingleValueQuery(PROPERTY_NAME_FIELD, key)));
      } else {
        bq =
            BoolQuery.of(
                p ->
                    p.must(getSingleValueQuery(PROPERTY_NAME_FIELD, key))
                        .mustNot(getSingleValueQuery("properties.value", pattern.trim())));
      }
    } else {
      bq =
          BoolQuery.of(
              p ->
                  p.must(getSingleValueQuery(PROPERTY_NAME_FIELD, key))
                      .must(getSingleValueQuery("properties.value", pattern.trim())));
    }
    return bq;
  }

  private static boolean isTrackTotalHits(
      Map.Entry<String, List<String>> parameter, boolean trackTotalHits) {
    Optional<String> firstTrackTotalHits = parameter.getValue().stream().findFirst();
    if (firstTrackTotalHits.isPresent()) {
      trackTotalHits = Boolean.parseBoolean(firstTrackTotalHits.get());
    }
    return trackTotalHits;
  }

  private static int parseCountParameter(Map.Entry<String, List<String>> parameter, int size) {
    try {
      Optional<String> maxSize =
          parameter.getValue().stream().max(Comparator.comparing(Integer::valueOf));
      if (maxSize.isPresent()) {
        size = Integer.parseInt(maxSize.get());
      }
    } catch (NumberFormatException _) {
      throw new ChannelValidationException(
          MessageFormat.format(
              TextUtil.SEARCH_FAILED_CAUSE, parameter, parameter.getKey() + " is not a number"));
    }
    return size;
  }

  private void addTagsQuery(
      Map.Entry<String, List<String>> parameter,
      String valueSplitPattern,
      boolean isNot,
      BoolQuery.Builder boolQuery) {
    for (String value : parameter.getValue()) {
      DisMaxQuery.Builder tagQuery = new DisMaxQuery.Builder();
      for (String pattern : value.split(valueSplitPattern)) {
        tagQuery.queries(
            NestedQuery.of(
                    n -> n.path("tags").query(getSingleValueQuery("tags.name", pattern.trim())))
                ._toQuery());
      }
      if (isNot) {
        boolQuery.mustNot(tagQuery.build()._toQuery());
      } else {
        boolQuery.must(tagQuery.build()._toQuery());
      }
    }
  }

  private void addNameQuery(
      Map.Entry<String, List<String>> parameter,
      String valueSplitPattern,
      boolean isNot,
      BoolQuery.Builder boolQuery) {
    for (String value : parameter.getValue()) {
      DisMaxQuery.Builder nameQuery = new DisMaxQuery.Builder();
      for (String pattern : value.split(valueSplitPattern)) {
        nameQuery.queries(getSingleValueQuery("name", pattern.trim()));
      }
      if (isNot) {
        boolQuery.mustNot(nameQuery.build()._toQuery());
      } else {
        boolQuery.must(nameQuery.build()._toQuery());
      }
    }
  }

  /**
   * The query for one pattern on one field. Every form matches the same documents as a
   * case-insensitive wildcard query on the field; they differ in what they cost.
   *
   * <ul>
   *   <li>A pattern of only {@code *} matches every document that has the field. An exists query
   *       finds them without visiting every term of the field.
   *   <li>A pattern without a wildcard is one value. A term query on the lowercase subfield looks
   *       it up directly (needs the lowercase subfields).
   *   <li>A channel name pattern that is more than a prefix, such as {@code *word*}, goes to the
   *       {@code wildcard} subfield of the name. It finds the candidates through an index of
   *       n-grams; the keyword field has to test every name, or every name with the prefix (needs
   *       the name wildcard subfield).
   *   <li>Everything else is a wildcard query on the field.
   * </ul>
   */
  private Query getSingleValueQuery(String name, String pattern) {
    if (!pattern.isEmpty() && pattern.chars().allMatch(c -> c == '*')) {
      return ExistsQuery.of(e -> e.field(name))._toQuery();
    }
    if (isLiteral(pattern) && queryFieldsVersion() >= LOWERCASE_SUBFIELDS) {
      return TermQuery.of(t -> t.field(name + LOWERCASE_SUBFIELD).value(pattern))._toQuery();
    }
    String field =
        NAME_FIELD.equals(name)
                && !isPrefix(pattern)
                && queryFieldsVersion() >= NAME_WILDCARD_SUBFIELD
            ? NAME_WILDCARD_FIELD
            : name;
    return WildcardQuery.of(w -> w.field(field).caseInsensitive(true).value(pattern))._toQuery();
  }

  /**
   * {@code abc*}: text and then only {@code *}. The keyword field answers this from one range of
   * its sorted terms.
   */
  private static boolean isPrefix(String pattern) {
    int star = pattern.indexOf('*');
    return star > 0
        && isLiteral(pattern.substring(0, star))
        && pattern.substring(star).chars().allMatch(c -> c == '*');
  }

  /** No wildcard and no escape character: the pattern is the value itself. */
  private static boolean isLiteral(String pattern) {
    return pattern.indexOf('*') < 0 && pattern.indexOf('?') < 0 && pattern.indexOf('\\') < 0;
  }

  private int queryFieldsVersion() {
    if ("true".equalsIgnoreCase(queryFieldsMode)) {
      return Integer.MAX_VALUE;
    }
    if ("false".equalsIgnoreCase(queryFieldsMode)) {
      return 0;
    }
    Integer version = queryFieldsVersion;
    if (version == null) {
      version = readQueryFieldsVersion();
      queryFieldsVersion = version;
    }
    return version;
  }

  /**
   * Reads which query subfields the channel index has. The index says so in {@code _meta} of its
   * mapping; an index that was created before the subfields existed says nothing, which is 0.
   */
  private int readQueryFieldsVersion() {
    String index = esService.getES_CHANNEL_INDEX();
    int version = Integer.MAX_VALUE;
    try {
      for (IndexMappingRecord mapping :
          client.indices().getMapping(g -> g.index(index)).result().values()) {
        JsonData meta = mapping.mappings().meta().get(QUERY_FIELDS_META);
        version = Math.min(version, meta == null ? 0 : meta.to(Integer.class));
      }
    } catch (IOException | RuntimeException e) {
      logger.log(Level.WARNING, "Could not read the mapping of index " + index, e);
      return 0;
    }
    int found = version == Integer.MAX_VALUE ? 0 : version;
    logger.log(
        Level.INFO,
        () -> MessageFormat.format("Index {0} has query subfields version {1}", index, found));
    return found;
  }

  private record BuiltQuery(
      BoolQuery.Builder boolQuery,
      Integer size,
      Integer from,
      Optional<String> searchAfter,
      boolean trackTotalHits) {}

  /**
   * Match count
   *
   * @param searchParameters channel search parameters
   * @return count of the number of matches to the provided query
   */
  public long count(MultiValueMap<String, String> searchParameters) {
    BuiltQuery builtQuery = getBuiltQuery(searchParameters);

    try {

      CountRequest.Builder countBuilder = new CountRequest.Builder();
      countBuilder
          .index(esService.getES_CHANNEL_INDEX())
          .query(builtQuery.boolQuery.build()._toQuery());
      CountResponse response = client.count(countBuilder.build());

      return response.count();
    } catch (ElasticsearchException | IOException e) {
      String message =
          MessageFormat.format(TextUtil.COUNT_FAILED_CAUSE, searchParameters, e.getMessage());
      logger.log(Level.SEVERE, message, e);
      throw new RepositoryException(message, e);
    }
  }

  /**
   * Match count
   *
   * @param propertyName channel search property name
   * @param propertyValue channel search property value
   * @return count of the number of matches to the provided query
   */
  public long countByProperty(String propertyName, String propertyValue) {
    MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
    params.add(propertyName, propertyValue == null ? "*" : propertyValue);
    return this.count(params);
  }

  /**
   * Match count
   *
   * @param tagName channel search tag
   * @return count of the number of matches to the provided query
   */
  public long countByTag(String tagName) {
    MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
    params.add("~tag", tagName);
    return this.count(params);
  }

  /**
   * Find one page of the channels that have the given property, sorted by name.
   *
   * @param propertyName channel search property name
   * @param searchAfter name of the last channel on the previous page, or {@code null} for the first
   *     page
   * @return the channels on the page
   */
  public List<Channel> findByProperty(String propertyName, String searchAfter) {
    MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
    params.add(propertyName, "*");
    return searchPage(params, searchAfter);
  }

  /**
   * Find one page of the channels that have the given tag, sorted by name.
   *
   * @param tagName channel search tag
   * @param searchAfter name of the last channel on the previous page, or {@code null} for the first
   *     page
   * @return the channels on the page
   */
  public List<Channel> findByTag(String tagName, String searchAfter) {
    MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
    params.add("~tag", tagName);
    return searchPage(params, searchAfter);
  }

  private List<Channel> searchPage(MultiValueMap<String, String> params, String searchAfter) {
    if (searchAfter != null) {
      params.add("~search_after", searchAfter);
    }
    return search(params).channels();
  }

  /**
   * Scroll-paginated search. Returns a page of channels and the ID to pass as scrollId on the next
   * call to advance the cursor. Accepts the same query parameters as {@link #search}.
   *
   * @param scrollId opaque cursor from a previous call, or {@code null} for the first page
   * @param searchParameters channel search parameters
   * @return next page with its cursor
   */
  public Scroll scroll(String scrollId, MultiValueMap<String, String> searchParameters) {
    BuiltQuery builtQuery = getBuiltQuery(searchParameters);
    requireNonNegativePaging(builtQuery, searchParameters);
    boolean hasScrollId = scrollId != null && !scrollId.isEmpty();
    if (hasScrollId && builtQuery.from > 0) {
      String message =
          MessageFormat.format(
              TextUtil.SEARCH_FAILED_CAUSE,
              searchParameters,
              "~from cannot be combined with a scroll id");
      throw new ChannelValidationException(message);
    }
    try {
      SearchRequest.Builder builder =
          new SearchRequest.Builder()
              .index(esService.getES_CHANNEL_INDEX())
              .query(builtQuery.boolQuery.build()._toQuery())
              .from(builtQuery.from)
              .size(builtQuery.size)
              .sort(SortOptions.of(o -> o.field(FieldSort.of(f -> f.field("name")))));
      if (hasScrollId) {
        builder.searchAfter(FieldValue.of(scrollId));
      }
      SearchResponse<Channel> response = client.search(builder.build(), Channel.class);
      List<Hit<Channel>> hits = response.hits().hits();
      return new Scroll(
          !hits.isEmpty() ? hits.get(hits.size() - 1).id() : null,
          hits.stream().map(Hit::source).toList());
    } catch (IOException | ElasticsearchException e) {
      String message =
          MessageFormat.format(TextUtil.SEARCH_FAILED_CAUSE, searchParameters, e.getMessage());
      throw new RepositoryException(message, e);
    }
  }

  @Override
  @SuppressWarnings("unchecked")
  public void deleteAllById(Iterable<? extends String> ids) {
    deleteAllByIdBestEffort((Iterable<String>) ids);
  }

  public long deleteAllByIdBestEffort(Iterable<String> ids) {
    List<String> idList = normalizeIds(ids);

    if (idList.isEmpty()) {
      return 0;
    }

    long deletedCount = 0;

    for (int i = 0; i < idList.size(); i += chunkSize) {
      List<String> chunk = idList.subList(i, Math.min(i + chunkSize, idList.size()));
      BulkRequest.Builder br = new BulkRequest.Builder();
      for (String id : chunk) {
        br.operations(op -> op.delete(del -> del.index(esService.getES_CHANNEL_INDEX()).id(id)));
      }
      br.refresh(Refresh.True);

      try {
        BulkResponse result = client.bulk(br.build());
        for (BulkResponseItem item : result.items()) {
          if (item.error() != null) {
            logger.log(
                Level.SEVERE,
                () ->
                    MessageFormat.format(
                        "Failed to delete channel id {0}: {1}", item.id(), item.error().reason()));
            continue;
          }
          if (Integer.valueOf(200).equals(item.status())) {
            deletedCount++;
          }
        }
      } catch (IOException e) {
        logger.log(
            Level.SEVERE,
            MessageFormat.format(
                "Bulk delete failed for chunk starting at index {0} with size {1}",
                i, chunk.size()),
            e);
      }
    }

    return deletedCount;
  }

  /**
   * Normalizes channel IDs by dropping null/blank values and removing duplicates while preserving
   * encounter order.
   *
   * @param ids raw channel IDs from request/repository callers
   * @return distinct, non-blank channel IDs in encounter order
   */
  private static List<String> normalizeIds(Iterable<String> ids) {
    return StreamSupport.stream(ids.spliterator(), false)
        .filter(id -> id != null && !id.isBlank())
        .collect(Collectors.toCollection(LinkedHashSet::new))
        .stream()
        .toList();
  }

  @PreDestroy
  public void shutdownExecutor() {
    executor.shutdown();
    try {
      if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
        executor.shutdownNow();
      }
    } catch (InterruptedException e) {
      executor.shutdownNow();
      Thread.currentThread().interrupt();
    }
  }
}
