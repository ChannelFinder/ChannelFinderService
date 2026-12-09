package org.phoebus.channelfinder.web.v0.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.util.List;
import org.phoebus.channelfinder.web.v0.dto.PropertyDto;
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
      description =
          "List property definitions without their channel memberships. Use Get property by name to include them.",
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
      description =
          "Get a property and its associated channels by case-insensitive name. "
              + "Set withChannels=false to omit the channel list.",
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
      summary = "Create or update a property",
      description =
          "Create or replace the named property. "
              + "If the payload includes channels, associate the property exclusively with those channels "
              + "and remove it from channels omitted from the list; "
              + "values are taken from the channel's embedded property data when provided. "
              + "The caller must belong to the property's owner group; Admin bypasses this ownership restriction.",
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
            responseCode = "403",
            description = "Forbidden",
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
      description =
          "Use the same channel replacement rules as "
              + "Create or update a property for each item in the array. Existing owners are retained.",
      requestBody =
          @io.swagger.v3.oas.annotations.parameters.RequestBody(
              content =
                  @Content(
                      mediaType = "application/json",
                      examples =
                          @ExampleObject(
                              name = "PropertyList",
                              value = "[{\"name\":\"foo\",\"owner\":\"admin\"}]"))),
      operationId = "createMultipleProperties",
      tags = {"Property"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Properties created",
            content =
                @Content(
                    array = @ArraySchema(schema = @Schema(implementation = PropertyDto.class)))),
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
            description = "Error while trying to create properties",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PutMapping()
  Iterable<PropertyDto> create(@RequestBody List<PropertyDto> properties);

  @Operation(
      summary = "Add property to a single channel",
      description =
          "Add the named property to one channel, replacing its value if already present. "
              + "The caller must belong to the property's owner group; Admin bypasses this restriction.",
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
            responseCode = "403",
            description = "Forbidden",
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
          "Add the property to channels in its payload, using each embedded property value. "
              + "Existing channel memberships are retained. "
              + "A changed property name or owner requires membership in both old and new owner groups. "
              + "The caller must belong to the property's owner group; Admin bypasses these restrictions.",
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
            responseCode = "403",
            description = "Forbidden",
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
      description =
          "As with Update a property, merge the supplied memberships and replace supplied values. "
              + "The bulk operation retains existing owners.",
      requestBody =
          @io.swagger.v3.oas.annotations.parameters.RequestBody(
              content =
                  @Content(
                      mediaType = "application/json",
                      examples =
                          @ExampleObject(
                              name = "PropertyList",
                              value = "[{\"name\":\"foo\",\"owner\":\"admin\",\"channels\":[]}]"))),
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
            responseCode = "403",
            description = "Forbidden",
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
  Iterable<PropertyDto> update(@RequestBody List<PropertyDto> properties);

  @Operation(
      summary = "Delete a property",
      description =
          "Remove the named property from all channels. The caller must belong to the property's owner group; "
              + "Admin bypasses this restriction.",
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
            responseCode = "403",
            description = "Forbidden",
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
          "Remove the named property from one channel. "
              + "The caller must belong to the property's owner group; "
              + "Admin bypasses this restriction.",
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
            responseCode = "403",
            description = "Forbidden",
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
}
