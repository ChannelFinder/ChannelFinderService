package org.phoebus.channelfinder.common;

public class CFResourceDescriptors {

  public static final String CF_SERVICE = "ChannelFinder";
  public static final String CF_SERVICE_INFO = CF_SERVICE;
  public static final String TAG_RESOURCE_URI = CF_SERVICE + "/resources/tags";
  public static final String PROPERTY_RESOURCE_URI = CF_SERVICE + "/resources/properties";
  public static final String CHANNEL_RESOURCE_URI = CF_SERVICE + "/resources/channels";
  public static final String SCROLL_RESOURCE_URI = CF_SERVICE + "/resources/scroll";
  public static final String CHANNEL_PROCESSOR_RESOURCE_URI = CF_SERVICE + "/resources/processors";

  public static final String SEARCH_PARAM_REFERENCE =
      "Filters use the syntax documented under Query channels (GET /ChannelFinder/resources/channels).";

  public static final String SEARCH_PARAM_DESCRIPTION =
      "Channel search expressions. A propertyName=valuePattern expression matches channels having "
          + "that property with a matching value; repeated values for one property are ORed. "
          + "Different expressions are ANDed. Use ~name=pattern for channel names and "
          + "~tag=pattern for tag names. Patterns support * (zero or more characters) and ? "
          + "(one character), case-insensitively; separate alternatives with a pipe, comma, or semicolon. Use ~size "
          + "to set the page size and ~from for the starting offset (these cannot be negative). "
          + "Without filters, all channels are listed. Percent-encode reserved characters in URLs.";
}
