package org.phoebus.channelfinder.service;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.phoebus.channelfinder.common.TextUtil;
import org.phoebus.channelfinder.entity.Channel;
import org.phoebus.channelfinder.entity.GroupCount;
import org.phoebus.channelfinder.entity.Property;
import org.phoebus.channelfinder.entity.SearchResult;
import org.phoebus.channelfinder.entity.Tag;
import org.phoebus.channelfinder.exceptions.BatchWriteException;
import org.phoebus.channelfinder.exceptions.ChannelNotFoundException;
import org.phoebus.channelfinder.exceptions.ChannelValidationException;
import org.phoebus.channelfinder.exceptions.PropertyNotFoundException;
import org.phoebus.channelfinder.exceptions.TagNotFoundException;
import org.phoebus.channelfinder.exceptions.UnauthorizedException;
import org.phoebus.channelfinder.repository.ChannelRepository;
import org.phoebus.channelfinder.repository.PropertyRepository;
import org.phoebus.channelfinder.repository.TagRepository;
import org.phoebus.channelfinder.service.AuthorizationService.ROLES;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

@Service
public class ChannelService {

  private static final Logger audit = Logger.getLogger(ChannelService.class.getName() + ".audit");

  @SuppressWarnings("java:S9436")
  private static final Logger logger = Logger.getLogger(ChannelService.class.getName());

  private static final String BATCH_OPERATION_SUBJECT = "channels batch";

  private final ChannelRepository channelRepository;
  private final TagRepository tagRepository;
  private final PropertyRepository propertyRepository;
  private final AuthorizationService authorizationService;
  private final ChannelProcessorService channelProcessorService;

  public ChannelService(
      ChannelRepository channelRepository,
      TagRepository tagRepository,
      PropertyRepository propertyRepository,
      AuthorizationService authorizationService,
      ChannelProcessorService channelProcessorService) {
    this.channelRepository = channelRepository;
    this.tagRepository = tagRepository;
    this.propertyRepository = propertyRepository;
    this.authorizationService = authorizationService;
    this.channelProcessorService = channelProcessorService;
  }

  public List<Channel> query(MultiValueMap<String, String> allRequestParams) {
    return channelRepository.search(allRequestParams).channels();
  }

  public SearchResult combinedQuery(MultiValueMap<String, String> allRequestParams) {
    return channelRepository.search(allRequestParams);
  }

  public long queryCount(MultiValueMap<String, String> allRequestParams) {
    return channelRepository.count(allRequestParams);
  }

  public GroupCount queryCountByProperty(
      String propertyName, MultiValueMap<String, String> allRequestParams) {
    return channelRepository.countByPropertyValue(propertyName, allRequestParams);
  }

  public Channel read(String channelName) {
    audit.log(Level.INFO, () -> MessageFormat.format(TextUtil.FIND_CHANNEL, channelName));
    return channelRepository
        .findById(channelName)
        .orElseThrow(() -> new ChannelNotFoundException(channelName));
  }

  public Channel create(String channelName, Channel channel) {
    requireRole(ROLES.CF_CHANNEL, channelName);
    audit.log(Level.INFO, () -> MessageFormat.format(TextUtil.CREATE_CHANNEL, channel.toLog()));

    validateChannel(channel);
    requireOwner(channel);

    if (!channelName.equals(channel.getName())) {
      channelRepository.findById(channel.getName()).ifPresent(this::requireOwner);
    }
    Optional<Channel> existingChannel = channelRepository.findById(channelName);
    if (existingChannel.isPresent()) {
      requireOwner(existingChannel.get());
    }

    resetOwnersToExisting(List.of(channel));

    Channel created = channelRepository.index(channel);
    // Indexing replaces a channel of the same name, so only a channel of another name is deleted.
    if (existingChannel.isPresent() && !channelName.equals(channel.getName())) {
      channelRepository.deleteById(channelName);
    }
    channelProcessorService.sendToProcessors(List.of(created));
    return created;
  }

  public Iterable<Channel> create(Iterable<Channel> channels) {
    requireRole(ROLES.CF_CHANNEL, BATCH_OPERATION_SUBJECT);

    List<Channel> channelList = StreamSupport.stream(channels.spliterator(), false).toList();
    Map<String, Channel> existing = findExistingChannels(channelList);

    for (Channel channel : channelList) {
      if (existing.containsKey(channel.getName())) {
        requireOwner(existing.get(channel.getName()));
        channel.setOwner(existing.get(channel.getName()).getOwner());
      } else {
        requireOwner(channel);
      }
    }

    validateChannels(channelList);
    resetOwnersToExisting(channelList);

    List<Channel> created;
    try {
      created = channelRepository.indexAll(channelList);
    } catch (BatchWriteException e) {
      channelProcessorService.sendToProcessors(e.getWritten());
      throw e;
    }
    channelProcessorService.sendToProcessors(created);
    return created;
  }

  public Channel update(String channelName, Channel channel) {
    requireRole(ROLES.CF_CHANNEL, channelName);
    validateChannel(channel);
    requireOwner(channel);

    Optional<Channel> existingChannel = channelRepository.findById(channelName);

    Channel newChannel;
    if (existingChannel.isPresent()) {
      requireOwner(existingChannel.get());
      newChannel = existingChannel.get();
      newChannel.setOwner(channel.getOwner());
      newChannel.addProperties(channel.getProperties());
      newChannel.addTags(channel.getTags());
      if (!channel.getName().equals(existingChannel.get().getName())) {
        channelRepository.findById(channel.getName()).ifPresent(this::requireOwner);
        channelRepository.deleteById(existingChannel.get().getName());
        newChannel.setName(channel.getName());
      }
    } else {
      channelRepository.findById(channel.getName()).ifPresent(this::requireOwner);
      newChannel = channel;
    }

    resetOwnersToExisting(List.of(channel));

    Channel updated = channelRepository.save(newChannel);
    channelProcessorService.sendToProcessors(List.of(updated));
    return updated;
  }

  public Iterable<Channel> update(Iterable<Channel> channels) {
    requireRole(ROLES.CF_CHANNEL, BATCH_OPERATION_SUBJECT);

    List<Channel> channelList = StreamSupport.stream(channels.spliterator(), false).toList();
    Map<String, Channel> existing = findExistingChannels(channelList);

    for (Channel channel : channelList) {
      if (existing.containsKey(channel.getName())) {
        requireOwner(existing.get(channel.getName()));
        channel.setOwner(existing.get(channel.getName()).getOwner());
      } else {
        requireOwner(channel);
      }
    }

    validateChannels(channelList);
    resetOwnersToExisting(channelList);

    List<Channel> updated;
    try {
      updated =
          StreamSupport.stream(channelRepository.saveAll(channelList).spliterator(), false)
              .collect(Collectors.toCollection(ArrayList::new));
    } catch (BatchWriteException e) {
      channelProcessorService.sendToProcessors(e.getWritten());
      throw e;
    }
    channelProcessorService.sendToProcessors(updated);
    return updated;
  }

  public void remove(String channelName) {
    requireRole(ROLES.CF_CHANNEL, channelName);
    audit.log(Level.INFO, () -> MessageFormat.format(TextUtil.DELETE_CHANNEL, channelName));

    Channel existing =
        channelRepository
            .findById(channelName)
            .orElseThrow(() -> new ChannelNotFoundException(channelName));
    requireOwner(existing);
    channelRepository.deleteById(channelName);
  }

  public long remove(Iterable<String> channelNames) {
    requireRole(ROLES.CF_CHANNEL, BATCH_OPERATION_SUBJECT);
    List<Channel> existingChannels = channelRepository.findAllById(channelNames);

    for (Channel existing : existingChannels) {
      requireOwner(existing);
      audit.log(
          Level.INFO, () -> MessageFormat.format(TextUtil.DELETE_CHANNEL, existing.getName()));
    }

    if (existingChannels.isEmpty()) {
      return 0;
    }

    return channelRepository.deleteAllByIdBestEffort(
        existingChannels.stream().map(Channel::getName).toList());
  }

  private Map<String, Channel> findExistingChannels(List<Channel> channels) {
    return channelRepository.findAllById(channels.stream().map(Channel::getName).toList()).stream()
        .collect(Collectors.toMap(Channel::getName, c -> c));
  }

  /**
   * Validates one channel payload.
   *
   * <p>Validation requires a non-empty channel name and owner, verifies that all referenced tags
   * and properties exist, and rejects null/empty property values.
   *
   * @param channel channel to validate
   */
  private void validateChannel(Channel channel) {
    validateChannels(List.of(channel));
  }

  /**
   * Validates each channel payload in the provided iterable.
   *
   * <p>For every channel, validation requires a non-empty name and owner, verifies that all
   * referenced tags and properties exist, and rejects null/empty property values.
   *
   * @param channels channels to validate
   */
  private void validateChannels(Iterable<Channel> channels) {
    Iterable<Tag> existingTags = tagRepository.findAll();
    Iterable<Property> existingProperties = propertyRepository.findAll();

    for (Channel channel : channels) {
      validateNotEmpty(channel);
      validateTagsExist(channel, existingTags);
      validatePropertiesExist(channel, existingProperties);
      validatePropertyValues(channel);
    }
  }

  /**
   * Validates that channel name and owner are non-null and non-empty.
   *
   * @param channel the channel to validate
   * @throws ChannelValidationException if name or owner is null or empty
   */
  private void validateNotEmpty(Channel channel) {
    if (channel.getName() == null || channel.getName().isEmpty()) {
      throw new ChannelValidationException(
          MessageFormat.format(TextUtil.CHANNEL_NAME_CANNOT_BE_NULL_OR_EMPTY, channel.toLog()));
    }
    if (channel.getOwner() == null || channel.getOwner().isEmpty()) {
      throw new ChannelValidationException(
          MessageFormat.format(TextUtil.CHANNEL_OWNER_CANNOT_BE_NULL_OR_EMPTY, channel.toLog()));
    }
  }

  /**
   * Validates that all referenced tags in the channel exist in ChannelFinder.
   *
   * @param channel the channel to validate
   * @param existingTags iterable of existing tags in ChannelFinder
   * @throws TagNotFoundException if any referenced tag does not exist
   */
  private void validateTagsExist(Channel channel, Iterable<Tag> existingTags) {
    Set<String> existingTagNames =
        StreamSupport.stream(existingTags.spliterator(), false)
            .map(Tag::getName)
            .collect(Collectors.toCollection(HashSet::new));

    for (Tag tag : channel.getTags()) {
      if (!existingTagNames.contains(tag.getName())) {
        throw new TagNotFoundException(tag.getName());
      }
    }
  }

  /**
   * Validates that all referenced properties in the channel exist in ChannelFinder.
   *
   * @param channel the channel to validate
   * @param existingProperties iterable of existing properties in ChannelFinder
   * @throws PropertyNotFoundException if any referenced property does not exist
   */
  private void validatePropertiesExist(Channel channel, Iterable<Property> existingProperties) {
    Set<String> existingPropertyNames =
        StreamSupport.stream(existingProperties.spliterator(), false)
            .map(Property::getName)
            .collect(Collectors.toCollection(HashSet::new));

    List<String> propNames = channel.getProperties().stream().map(Property::getName).toList();
    for (String propName : propNames) {
      if (!existingPropertyNames.contains(propName)) {
        throw new PropertyNotFoundException(propName);
      }
    }
  }

  /**
   * Validates that all property values in the channel are non-null and non-empty.
   *
   * @param channel the channel to validate
   * @throws ChannelValidationException if any property value is null or empty
   */
  private void validatePropertyValues(Channel channel) {
    List<String> propNames = channel.getProperties().stream().map(Property::getName).toList();
    List<String> propValues = channel.getProperties().stream().map(Property::getValue).toList();

    for (int i = 0; i < propValues.size(); i++) {
      String value = propValues.get(i);
      if (value == null || value.isEmpty()) {
        throw new ChannelValidationException(
            MessageFormat.format(TextUtil.PROPERTY_VALUE_NULL_OR_EMPTY, propNames.get(i), value));
      }
    }
  }

  private void requireRole(ROLES role, Object subject) {
    if (!authorizationService.isAuthorizedRole(
        SecurityContextHolder.getContext().getAuthentication(), role)) {
      throw new UnauthorizedException(
          MessageFormat.format(TextUtil.USER_NOT_AUTHORIZED_ON_CHANNEL, subject));
    }
  }

  private void requireOwner(Channel channel) {
    if (!authorizationService.isAuthorizedOwner(
        SecurityContextHolder.getContext().getAuthentication(), channel)) {
      throw new UnauthorizedException(
          MessageFormat.format(TextUtil.USER_NOT_AUTHORIZED_ON_CHANNEL, channel.toLog()));
    }
  }

  private void resetOwnersToExisting(Iterable<Channel> channels) {
    Map<String, String> propOwners =
        StreamSupport.stream(propertyRepository.findAll().spliterator(), true)
            .collect(Collectors.toUnmodifiableMap(Property::getName, Property::getOwner));
    Map<String, String> tagOwners =
        StreamSupport.stream(tagRepository.findAll().spliterator(), true)
            .collect(Collectors.toUnmodifiableMap(Tag::getName, Tag::getOwner));

    for (Channel channel : channels) {
      channel.getProperties().forEach(prop -> prop.setOwner(propOwners.get(prop.getName())));
      channel.getTags().forEach(tag -> tag.setOwner(tagOwners.get(tag.getName())));
    }
  }
}
