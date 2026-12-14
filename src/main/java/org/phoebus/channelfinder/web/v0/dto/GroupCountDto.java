package org.phoebus.channelfinder.web.v0.dto;

import java.util.Map;

/**
 * The channels that match a query, counted for each value of one property.
 *
 * @param property the property the channels are grouped by
 * @param channels the number of channels that match the query
 * @param withProperty how many of those channels have the property
 * @param other the number of channels in the groups that are not listed in {@code counts}
 * @param counts the number of channels for each value of the property, largest group first
 */
public record GroupCountDto(
    String property, long channels, long withProperty, long other, Map<String, Long> counts) {}
