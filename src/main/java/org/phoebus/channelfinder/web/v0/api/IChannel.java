package org.phoebus.channelfinder.web.v0.api;

import static org.phoebus.channelfinder.common.CFResourceDescriptors.SEARCH_PARAM_DESCRIPTION;
import static org.phoebus.channelfinder.common.CFResourceDescriptors.SEARCH_PARAM_REFERENCE;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.util.List;
import org.phoebus.channelfinder.web.v0.dto.ChannelDto;
import org.phoebus.channelfinder.web.v0.dto.SearchResultDto;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

public interface IChannel {

  @Operation(
      summary = "Query channels",
      description =
          "Return a page of matching channels. Use the scroll API for results beyond the normal 10,000-hit search window.",
      operationId = "queryChannels",
      tags = {"Channel"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "List of channels",
            content =
                @Content(
                    array = @ArraySchema(schema = @Schema(implementation = ChannelDto.class)))),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to find all channels",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @GetMapping
  List<ChannelDto> query(
      @Parameter(
              description = SEARCH_PARAM_DESCRIPTION,
              examples = {
                @ExampleObject(name = "PropertyWildcard", value = "{\"domain\":[\"storage*\"]}"),
                @ExampleObject(
                    name = "CombinedFilters",
                    value = "{\"cell\":[\"14\"],\"type\":[\"setpoint\"],\"~tag\":[\"archived\"]}"),
                @ExampleObject(
                    name = "ChannelNameWildcard",
                    value = "{\"~name\":[\"SR:C01-MG:G02A<QDP:H2>Fld:*\"]}")
              })
          @RequestParam
          MultiValueMap<String, String> allRequestParams);

  @Operation(
      summary = "Combined query for channels",
      description =
          "Return a match count and a page of channels. Set ~track_total_hits=true to request an exact total count independent of pagination.",
      operationId = "combinedQueryChannels",
      tags = {"Channel"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "The match count and the requested page of channels",
            content = @Content(schema = @Schema(implementation = SearchResultDto.class))),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid request - response size exceeded",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to find all channels",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @GetMapping("/combined")
  SearchResultDto combinedQuery(
      @Parameter(description = SEARCH_PARAM_REFERENCE) @RequestParam
          MultiValueMap<String, String> allRequestParams);

  @Operation(
      summary = "Count channels matching query",
      description = "Count all matches without applying pagination.",
      operationId = "countChannels",
      tags = {"Channel"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "The number of channels matching the query",
            content = @Content(schema = @Schema(implementation = Long.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to count the result for channel-query",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @GetMapping("/count")
  long queryCount(
      @Parameter(description = SEARCH_PARAM_REFERENCE) @RequestParam
          MultiValueMap<String, String> allRequestParams);

  @Operation(
      summary = "Get channel by name",
      description = "Retrieve a Channel instance by its name.",
      operationId = "getChannelByName",
      tags = {"Channel"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Channel with the specified name",
            content = @Content(schema = @Schema(implementation = ChannelDto.class))),
        @ApiResponse(
            responseCode = "404",
            description = "Channel not found",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @GetMapping("/{channelName}")
  ChannelDto read(@PathVariable("channelName") String channelName);

  @Operation(
      summary = "Create or replace a channel",
      description =
          "Create or replace a channel using the payload's name, properties, and tags. "
              + "If the path names an existing channel and the payload supplies a different name, "
              + "the old channel is removed. The caller must belong to the supplied owner group "
              + "and, when replacing a channel, to its current owner group. Admin bypasses these checks.",
      operationId = "createOrReplaceChannel",
      tags = {"Channel"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "The created/replaced channel",
            content = @Content(schema = @Schema(implementation = ChannelDto.class))),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "403",
            description = "Forbidden",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "404",
            description = "Channel, Tag, or property not found",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to create channel",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PutMapping("/{channelName}")
  ChannelDto create(
      @PathVariable("channelName") String channelName, @RequestBody ChannelDto channel);

  @Operation(
      summary = "Create or replace multiple channels",
      description =
          "Create or replace each channel by its payload name. Unlike the single-channel operation, "
              + "this cannot rename a channel and retains existing owners.",
      requestBody =
          @io.swagger.v3.oas.annotations.parameters.RequestBody(
              content =
                  @Content(
                      mediaType = "application/json",
                      examples =
                          @ExampleObject(
                              name = "ChannelList",
                              value =
                                  "[{\"name\":\"foo\",\"owner\":\"admin\",\"properties\":[],\"tags\":[]}]"))),
      operationId = "createOrReplaceChannels",
      tags = {"Channel"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "The created/replaced channels",
            content =
                @Content(
                    array = @ArraySchema(schema = @Schema(implementation = ChannelDto.class)))),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "403",
            description = "Forbidden",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "404",
            description = "Tag, or property not found",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to create channels",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PutMapping
  Iterable<ChannelDto> create(@RequestBody List<ChannelDto> channels);

  @Operation(
      summary = "Update a channel",
      description =
          "Merge the supplied properties and tags into the channel named by the path. "
              + "Omitted properties and tags are retained. The payload can rename the channel "
              + "or change its owner. If the path names no existing channel, create one from the payload. "
              + "The ownership checks are the same as for Create or replace a channel.",
      operationId = "updateChannel",
      tags = {"Channel"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "The updated channel",
            content = @Content(schema = @Schema(implementation = ChannelDto.class))),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "403",
            description = "Forbidden",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "404",
            description = "Channel, Tag, or property not found",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to update channel",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PostMapping("/{channelName}")
  ChannelDto update(
      @PathVariable("channelName") String channelName, @RequestBody ChannelDto channel);

  @Operation(
      summary = "Update multiple channels",
      description =
          "Merge properties and tags as in Update a channel, matching each channel by its payload name. "
              + "The bulk operation cannot rename channels or change existing owners.",
      requestBody =
          @io.swagger.v3.oas.annotations.parameters.RequestBody(
              content =
                  @Content(
                      mediaType = "application/json",
                      examples =
                          @ExampleObject(
                              name = "ChannelList",
                              value =
                                  "[{\"name\":\"foo\",\"owner\":\"admin\",\"properties\":[],\"tags\":[]}]"))),
      operationId = "updateChannels",
      tags = {"Channel"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "The updated channels",
            content =
                @Content(
                    array = @ArraySchema(schema = @Schema(implementation = ChannelDto.class)))),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "403",
            description = "Forbidden",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "404",
            description = "Channel not found",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to update channels",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PostMapping()
  Iterable<ChannelDto> update(@RequestBody List<ChannelDto> channels);

  @Operation(
      summary = "Delete a channel",
      description =
          "Delete the named channel and all of its properties and tags. "
              + "The caller must belong to the channel's owner group; Admin bypasses this ownership restriction.",
      operationId = "deleteChannel",
      tags = {"Channel"})
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Channel deleted"),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "403",
            description = "Forbidden",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "404",
            description = "Channel not found",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to delete channel",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @DeleteMapping("/{channelName}")
  void remove(@PathVariable("channelName") String channelName);

  @Operation(
      summary = "Delete multiple channels",
      description = "Delete multiple channel instances identified by a request-body list of names.",
      operationId = "deleteChannels",
      tags = {"Channel"})
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Number of channels deleted"),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "403",
            description = "Forbidden",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to delete channels",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @DeleteMapping
  long remove(@RequestBody List<String> channelNames);
}
