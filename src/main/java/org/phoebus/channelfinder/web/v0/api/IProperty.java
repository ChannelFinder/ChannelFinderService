package org.phoebus.channelfinder.web.v0.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.phoebus.channelfinder.web.v0.dto.PropertyDto;
import org.phoebus.channelfinder.web.v0.dto.PropertyValueResultDto;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

public interface IProperty {

  @Operation(
      summary = "List all properties",
      description = "Retrieve the list of all properties in the database.",
      operationId = "listProperties",
      tags = {"Property"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "List of properties",
            content =
                @Content(
                    array = @ArraySchema(schema = @Schema(implementation = PropertyDto.class)))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while listing properties",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @GetMapping
  Iterable<PropertyDto> list();

  @Operation(
      summary = "Get property by name",
      description = "Retrieve a property by its name. Optionally include its channels.",
      operationId = "getPropertyByName",
      tags = {"Property"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Fetch property by propertyName",
            content = @Content(schema = @Schema(implementation = PropertyDto.class))),
        @ApiResponse(
            responseCode = "404",
            description = "Property not found",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @GetMapping("/{propertyName}")
  PropertyDto read(
      @PathVariable("propertyName") String propertyName,
      @RequestParam(value = "withChannels", defaultValue = "true") boolean withChannels);

  @Operation(
      summary = "List property values",
      description =
          "Retrieve one page of distinct property values in ascending order. Each value has its"
              + " matching property-entry count; 'totalPropertyCount' is the total number of"
              + " matching property entries. 'afterKey' is Elasticsearch's composite after_key,"
              + " or null if none was returned. To request the next page, pass a non-null"
              + " 'afterKey' as 'after'. The page size defaults to and is capped at"
              + " elasticsearch.query.size.",
      operationId = "listPropertyValues",
      tags = {"Property"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Property values",
            content = @Content(schema = @Schema(implementation = PropertyValueResultDto.class))),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid size",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "404",
            description = "Property not found",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while listing property values",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @GetMapping("/{propertyName}/values")
  PropertyValueResultDto listValues(
      @PathVariable("propertyName") String propertyName,
      @Parameter(
              description =
                  "Page size, at least 1. Defaults to and is capped at elasticsearch.query.size")
          @RequestParam(value = "size", required = false)
          Integer size,
      @Parameter(
              description =
                  "afterKey of the previous page, URL-encoded as needed; omit for the first page")
          @RequestParam(value = "after", required = false)
          String after);

  @Operation(
      summary = "Create or update a property",
      description = "Create and exclusively update the property identified by the path parameter.",
      operationId = "createOrUpdateProperty",
      tags = {"Property"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Property created",
            content = @Content(schema = @Schema(implementation = PropertyDto.class))),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "404",
            description = "Property not found",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to create property",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PutMapping("/{propertyName}")
  PropertyDto create(
      @PathVariable("propertyName") String propertyName, @RequestBody PropertyDto property);

  @Operation(
      summary = "Create multiple properties",
      description = "Create multiple properties in a single request.",
      operationId = "createMultipleProperties",
      tags = {"Property"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Properties created",
            content = @Content(schema = @Schema(implementation = PropertyDto.class))),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to create properties",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PutMapping()
  Iterable<PropertyDto> create(@RequestBody Iterable<PropertyDto> properties);

  @Operation(
      summary = "Add property to a single channel",
      description =
          "Add the property identified by propertyName to the channel identified by channelName.",
      operationId = "addPropertyToChannel",
      tags = {"Property"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Property added to the channel",
            content = @Content(schema = @Schema(implementation = PropertyDto.class))),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "404",
            description = "Property-, or Channel-name does not exist",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to add property",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PutMapping("/{propertyName}/{channelName}")
  PropertyDto addSingle(
      @PathVariable("propertyName") String propertyName,
      @PathVariable("channelName") String channelName,
      @RequestBody PropertyDto property);

  @Operation(
      summary = "Update a property",
      description =
          "Update the property identified by the path parameter, adding it to all channels in the payload.",
      operationId = "updateProperty",
      tags = {"Property"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Property updated",
            content = @Content(schema = @Schema(implementation = PropertyDto.class))),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "404",
            description = "Property does not exist",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to update property",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PostMapping("/{propertyName}")
  PropertyDto update(
      @PathVariable("propertyName") String propertyName, @RequestBody PropertyDto property);

  @Operation(
      summary = "Update multiple properties",
      description = "Update multiple properties and all appropriate channels.",
      operationId = "updateMultipleProperties",
      tags = {"Property"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Properties updated",
            content =
                @Content(
                    array = @ArraySchema(schema = @Schema(implementation = PropertyDto.class)))),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "404",
            description = "Property does not exist",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to update properties",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PostMapping()
  Iterable<PropertyDto> update(@RequestBody Iterable<PropertyDto> properties);

  @Operation(
      summary = "Delete a property",
      description = "Delete the property identified by the path parameter from all channels.",
      operationId = "deleteProperty",
      tags = {"Property"})
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Property deleted"),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "404",
            description = "Property does not exist",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to delete property",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @DeleteMapping("/{propertyName}")
  void remove(@PathVariable("propertyName") String propertyName);

  @Operation(
      summary = "Delete property from a channel",
      description =
          "Delete the property identified by propertyName from the channel identified by channelName.",
      operationId = "deletePropertyFromChannel",
      tags = {"Property"})
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Property deleted from the channel"),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "404",
            description = "Property does not exist",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to delete property from a channel",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @DeleteMapping("/{propertyName}/{channelName}")
  void removeSingle(
      @PathVariable("propertyName") String propertyName,
      @PathVariable("channelName") String channelName);

  /**
   * Checks if 1. the property name is not null and matches the name in the body 2. the property
   * owner is not null or empty 3. all the listed channels exist and have the property with a non
   * null and non empty value
   *
   * @param property validate property
   */
}
