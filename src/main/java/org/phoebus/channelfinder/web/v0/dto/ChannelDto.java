package org.phoebus.channelfinder.web.v0.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.List;

@Schema(
    description =
        "A directory entry with a case-insensitive channel name, owner group, properties, and tags. All names and values are strings.",
    example =
        "{\"name\":\"ChannelName\",\"owner\":\"cf-channels\",\"properties\":[{\"name\":\"PropertyName\",\"value\":\"PropertyValue\",\"owner\":\"cf-properties\",\"channels\":[]}],\"tags\":[{\"name\":\"Tag\",\"owner\":\"cf-tags\",\"channels\":[]}]}")
public record ChannelDto(
    String name, String owner, List<PropertyDto> properties, List<TagDto> tags) {

  public ChannelDto {
    properties = properties != null ? properties : new ArrayList<>();
    tags = tags != null ? tags : new ArrayList<>();
  }

  public ChannelDto(String name, String owner) {
    this(name, owner, new ArrayList<>(), new ArrayList<>());
  }
}
