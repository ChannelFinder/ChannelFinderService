package org.phoebus.channelfinder.web.v0.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.List;

@Schema(
    description =
        "A case-insensitive property name and string value owned by a group. The optional channels list describes the channels to which the property applies.",
    example =
        "{\"name\":\"PropertyName\",\"value\":\"PropertyValue\",\"owner\":\"cf-properties\",\"channels\":[]}")
public record PropertyDto(String name, String owner, String value, List<ChannelDto> channels) {

  public PropertyDto {
    channels = channels != null ? channels : new ArrayList<>();
  }

  public PropertyDto(String name, String owner, String value) {
    this(name, owner, value, new ArrayList<>());
  }
}
