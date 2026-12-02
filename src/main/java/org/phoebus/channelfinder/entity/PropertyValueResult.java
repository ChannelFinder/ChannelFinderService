package org.phoebus.channelfinder.entity;

import java.util.List;

/**
 * One page of distinct property values.
 *
 * @param values the values on this page, each with its matching property-entry count
 * @param afterKey Elasticsearch composite after_key, or {@code null} if none was returned; pass a
 *     non-null key as {@code after} to request the next page
 * @param totalPropertyCount filter-level doc_count for all matching property entries, not just
 *     entries on this page
 */
public record PropertyValueResult(
    List<PropertyValue> values, String afterKey, long totalPropertyCount) {

  public record PropertyValue(String value, long count) {}
}
