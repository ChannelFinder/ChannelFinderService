package org.phoebus.channelfinder.web.v0.dto;

import java.util.List;

public record PropertyValueResultDto(
    List<PropertyValue> values, String afterKey, long totalPropertyCount) {

  public record PropertyValue(String value, long count) {}
}
