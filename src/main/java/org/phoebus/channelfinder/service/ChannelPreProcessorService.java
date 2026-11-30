package org.phoebus.channelfinder.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.phoebus.channelfinder.entity.Channel;
import org.phoebus.channelfinder.entity.Property;
import org.phoebus.channelfinder.entity.Tag;
import org.phoebus.channelfinder.exceptions.ChannelPreProcessException;
import org.phoebus.channelfinder.processor.ChannelPreProcessor;
import org.phoebus.channelfinder.processor.PreProcessResult;
import org.springframework.stereotype.Service;

/**
 * Manages and orchestrates multiple {@link ChannelPreProcessor} implementations.
 *
 * <p>Runs enabled preprocessors in sequence, each receiving the same deep-copied snapshot of the
 * incoming channels and existing state. Preprocessors are isolated: they cannot modify the real
 * channels and cannot see warnings or results from other preprocessors. Exceptions from any
 * preprocessor immediately propagate and abort processing. Warnings are aggregated across all
 * preprocessors for logging and API visibility.
 */
@Service
public class ChannelPreProcessorService {

  private static final Logger logger = Logger.getLogger(ChannelPreProcessorService.class.getName());

  private final List<ChannelPreProcessor> preProcessors;

  public ChannelPreProcessorService(List<ChannelPreProcessor> preProcessors) {
    this.preProcessors = preProcessors != null ? preProcessors : new ArrayList<>();
  }

  /**
   * Runs all enabled pre-processors on the given channels in order, aggregating their warnings.
   *
   * <p>Each preprocessor receives a deep copy of the input channels and existing state, made once
   * per call. Preprocessors run in isolation and cannot see results from previous preprocessors. If
   * any preprocessor throws an exception, it immediately propagates and stops all further
   * processing.
   *
   * @param channels the channels to inspect; unchanged by this operation.
   * @param existingChannels a map of channels currently stored in the service, keyed by name.
   * @return an aggregated {@link PreProcessResult} combining warnings from all enabled
   *     preprocessors. If no preprocessors run, an empty result is returned.
   * @throws ChannelPreProcessException if any preprocessor throws, aborting the operation.
   */
  public PreProcessResult preProcess(
      List<Channel> channels, Map<String, Channel> existingChannels) {
    Map<String, List<String>> aggregatedWarnings = new HashMap<>();
    if (preProcessors.stream().noneMatch(ChannelPreProcessor::enabled)) {
      return new PreProcessResult(aggregatedWarnings, "aggregated");
    }

    // Deep copy once so preprocessors see a consistent snapshot that later steps (e.g. the merge
    // in ChannelService.update) cannot change, and so they cannot modify the channels themselves
    List<Channel> channelsSnapshot =
        channels.stream().map(ChannelPreProcessorService::copy).toList();
    Map<String, Channel> existingSnapshot =
        existingChannels.entrySet().stream()
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, e -> copy(e.getValue())));

    for (ChannelPreProcessor processor : preProcessors) {
      if (!processor.enabled()) {
        logger.log(
            Level.FINE,
            () ->
                String.format(
                    "Preprocessor '%s' is disabled; skipping.",
                    processor.preProcessorInfo().name()));
        continue;
      }

      logger.log(
          Level.FINE,
          () ->
              String.format(
                  "Running preprocessor '%s' on %d channels.",
                  processor.preProcessorInfo().name(), channels.size()));

      PreProcessResult result = processor.preProcess(channelsSnapshot, existingSnapshot);

      // Aggregate warnings from this preprocessor
      result
          .warnings()
          .forEach(
              (channelName, warnings) ->
                  aggregatedWarnings
                      .computeIfAbsent(channelName, k -> new ArrayList<>())
                      .addAll(warnings));

      if (result.hasWarnings()) {
        logger.log(
            Level.INFO,
            () ->
                String.format(
                    "Preprocessor '%s' returned warnings for %d channels.",
                    result.preprocessorName(), result.warnings().size()));
      }
    }

    return new PreProcessResult(aggregatedWarnings, "aggregated");
  }

  private static Channel copy(Channel channel) {
    List<Property> properties =
        channel.getProperties() == null
            ? List.of()
            : channel.getProperties().stream()
                .map(p -> new Property(p.getName(), p.getOwner(), p.getValue()))
                .toList();
    List<Tag> tags =
        channel.getTags() == null
            ? List.of()
            : channel.getTags().stream().map(t -> new Tag(t.getName(), t.getOwner())).toList();
    return new Channel(channel.getName(), channel.getOwner(), properties, tags);
  }
}
