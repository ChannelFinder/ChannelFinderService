package org.phoebus.channelfinder.api.v0;

import org.springframework.test.context.TestPropertySource;

/**
 * Runs the tests of the channel query language without the query subfields of the channel index,
 * the way an index that was created by an older version is searched. The answers must be the same.
 */
@TestPropertySource(properties = "elasticsearch.channel.query_fields=false")
class ChannelQueryWithoutSubfieldsApiIT extends ChannelQueryApiIT {}
