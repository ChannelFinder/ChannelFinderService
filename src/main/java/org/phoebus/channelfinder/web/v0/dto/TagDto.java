package org.phoebus.channelfinder.web.v0.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.List;

@Schema(
    description =
        "A case-insensitive tag name owned by a group. The optional channels list describes the channels carrying the tag.",
    example = "{\"name\":\"Tag\",\"owner\":\"cf-tags\",\"channels\":[]}")
public record TagDto(String name, String owner, List<ChannelDto> channels) {

  public TagDto {
    channels = channels != null ? channels : new ArrayList<>();
  }

  public TagDto(String name, String owner) {
    this(name, owner, new ArrayList<>());
  }
}
