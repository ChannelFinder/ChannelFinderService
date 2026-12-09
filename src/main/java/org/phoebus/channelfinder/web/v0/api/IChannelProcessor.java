package org.phoebus.channelfinder.web.v0.api;

import static org.phoebus.channelfinder.common.CFResourceDescriptors.SEARCH_PARAM_REFERENCE;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.util.List;
import org.phoebus.channelfinder.service.model.archiver.ChannelProcessorInfo;
import org.phoebus.channelfinder.web.v0.dto.ChannelDto;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

public interface IChannelProcessor {

  @Operation(
      summary = "Get processor count",
      description = "Return the number of registered processors.",
      operationId = "getProcessorCount",
      tags = {"ChannelProcessor"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Number of channel-processors",
            content = @Content(schema = @Schema(implementation = Long.class)))
      })
  @GetMapping("/count")
  long processorCount();

  @Operation(
      summary = "Get processor info",
      description = "Return information about every registered processor.",
      operationId = "getProcessorInfo",
      tags = {"ChannelProcessor"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "List of processor-info",
            content =
                @Content(
                    array =
                        @ArraySchema(
                            schema = @Schema(implementation = ChannelProcessorInfo.class))))
      })
  @GetMapping("/processors")
  List<ChannelProcessorInfo> processorInfo();

  @Operation(
      summary = "Process all channels",
      description =
          "Submit all channels to enabled processors. Requires the Admin role. "
              + "Returns the number of channels selected for asynchronous processing, "
              + "not the number successfully processed.",
      operationId = "processAllChannels",
      tags = {"ChannelProcessor"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Number of channels where processor was called",
            content = @Content(schema = @Schema(implementation = Long.class))),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "403",
            description = "Forbidden",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PutMapping("/process/all")
  long processAllChannels();

  @Operation(
      summary = "Process channels by query",
      description =
          "Like Process all channels, but only submits matching channels and does not require the Admin role. "
              + "Authentication is required.",
      operationId = "processChannelsByQuery",
      tags = {"ChannelProcessor"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Number of channels where processor was called",
            content = @Content(schema = @Schema(implementation = Long.class)))
      })
  @PutMapping("/process/query")
  long processChannels(
      @Parameter(description = SEARCH_PARAM_REFERENCE) @RequestParam
          MultiValueMap<String, String> allRequestParams);

  @Operation(
      summary = "Process supplied channels",
      description =
          "Submit the channels in the JSON request body to enabled processors for asynchronous processing. "
              + "Requires authentication.",
      tags = {"ChannelProcessor"})
  @PutMapping("/process/channels")
  void processChannels(@RequestBody List<ChannelDto> channels);

  @Operation(
      summary = "Enable or disable a processor",
      description =
          "Set a registered processor's enabled state. The enabled query parameter defaults to true. "
              + "Requires authentication.",
      tags = {"ChannelProcessor"})
  @PutMapping(
      value = "/processor/{processorName}/enabled",
      produces = {"application/json"},
      consumes = {"application/json"})
  void setProcessorEnabled(
      @PathVariable("processorName") String processorName,
      @Parameter(description = "Value of enabled to set, default value: true")
          @RequestParam(required = false, name = "enabled", defaultValue = "true")
          Boolean enabled);
}
