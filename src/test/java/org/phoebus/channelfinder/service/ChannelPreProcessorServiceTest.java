package org.phoebus.channelfinder.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.phoebus.channelfinder.entity.Channel;
import org.phoebus.channelfinder.entity.Property;
import org.phoebus.channelfinder.entity.Tag;
import org.phoebus.channelfinder.processor.ChannelPreProcessor;
import org.phoebus.channelfinder.processor.ChannelPreProcessorInfo;
import org.phoebus.channelfinder.processor.PreProcessResult;

class ChannelPreProcessorServiceTest {

  /** Records what it receives and then tries to modify it. */
  private static class RecordingPreProcessor implements ChannelPreProcessor {
    private boolean enabled = true;
    List<Channel> channels;
    Map<String, Channel> existing;

    @Override
    public boolean enabled() {
      return enabled;
    }

    @Override
    public void setEnabled(boolean enabled) {
      this.enabled = enabled;
    }

    @Override
    public ChannelPreProcessorInfo preProcessorInfo() {
      return new ChannelPreProcessorInfo("recording", enabled, Map.of());
    }

    @Override
    public PreProcessResult preProcess(List<Channel> channels, Map<String, Channel> existing) {
      this.channels = channels;
      this.existing = existing;
      channels.get(0).setOwner("changed-by-preprocessor");
      return new PreProcessResult(Map.of(), "recording");
    }
  }

  private static Channel channel(String name, String pvStatus) {
    return new Channel(
        name,
        "owner",
        new ArrayList<>(List.of(new Property("pvStatus", "owner", pvStatus))),
        new ArrayList<>(List.of(new Tag("tag", "owner"))));
  }

  @Test
  void preProcessorsReceiveDeepCopies() {
    RecordingPreProcessor recorder = new RecordingPreProcessor();
    ChannelPreProcessorService service = new ChannelPreProcessorService(List.of(recorder));
    Channel incoming = channel("ch", "Active");
    Channel existing = channel("ch", "Inactive");

    service.preProcess(List.of(incoming), Map.of("ch", existing));

    // Preprocessor changes do not leak into the real channels
    assertThat(incoming.getOwner()).isEqualTo("owner");

    // Later changes to the real channels (e.g. the merge in update) do not affect the snapshot
    existing.addProperty(new Property("pvStatus", "owner", "Active"));
    Channel snapshot = recorder.existing.get("ch");
    assertThat(snapshot).isNotSameAs(existing);
    assertThat(snapshot.getProperties())
        .containsExactly(new Property("pvStatus", "owner", "Inactive"));
    assertThat(snapshot.getTags()).containsExactly(new Tag("tag", "owner"));
  }

  @Test
  void disabledPreProcessorsAreNotCalled() {
    RecordingPreProcessor recorder = new RecordingPreProcessor();
    recorder.setEnabled(false);
    ChannelPreProcessorService service = new ChannelPreProcessorService(List.of(recorder));

    PreProcessResult result = service.preProcess(List.of(channel("ch", "Active")), Map.of());

    assertThat(recorder.channels).isNull();
    assertThat(result.hasWarnings()).isFalse();
  }
}
