package org.phoebus.channelfinder.web.v0.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.util.List;
import org.phoebus.channelfinder.web.v0.dto.TagDto;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

public interface ITag {

  @Operation(
      summary = "List all tags",
      description =
          "List tag definitions without their channel memberships. Use Get tag by name to include them.",
      operationId = "listTags",
      tags = {"Tag"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "List all Tags",
            content =
                @Content(array = @ArraySchema(schema = @Schema(implementation = TagDto.class)))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to list all Tags",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @GetMapping
  Iterable<TagDto> list();

  @Operation(
      summary = "Get tag by name",
      description =
          "Get a tag and its associated channels by case-insensitive name. "
              + "Set withChannels=false to omit the channel list.",
      operationId = "getTagByName",
      tags = {"Tag"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Finding Tag by tagName",
            content = @Content(schema = @Schema(implementation = TagDto.class))),
        @ApiResponse(
            responseCode = "404",
            description = "Tag not found",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @GetMapping("/{tagName}")
  TagDto read(
      @PathVariable("tagName") String tagName,
      @RequestParam(value = "withChannels", defaultValue = "true") boolean withChannels);

  @Operation(
      summary = "Create or update a tag",
      description =
          "Create or replace the named tag. If the payload includes channels, "
              + "associate the tag exclusively with those channels and remove it from channels omitted from the list. "
              + "The caller must belong to the tag's owner group; Admin bypasses this ownership restriction.",
      operationId = "createOrUpdateTag",
      tags = {"Tag"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Tag created and updated",
            content = @Content(schema = @Schema(implementation = TagDto.class))),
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
            description = "Tag-, or Channel-name does not exist",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to create/update Tag",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PutMapping("/{tagName}")
  TagDto create(@PathVariable("tagName") String tagName, @RequestBody TagDto tag);

  @Operation(
      summary = "Create multiple tags",
      description =
          "Use the same channel replacement rules as Create or update a tag for each item in the array. "
              + "Existing owners are retained.",
      requestBody =
          @io.swagger.v3.oas.annotations.parameters.RequestBody(
              content =
                  @Content(
                      mediaType = "application/json",
                      examples =
                          @ExampleObject(
                              name = "TagList",
                              value = "[{\"name\":\"foo\",\"owner\":\"admin\"}]"))),
      operationId = "createMultipleTags",
      tags = {"Tag"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Tags created",
            content =
                @Content(array = @ArraySchema(schema = @Schema(implementation = TagDto.class)))),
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
            description = "Tag-, or Channel-name does not exist",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while trying to create Tags",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PutMapping()
  Iterable<TagDto> create(@RequestBody List<TagDto> tags);

  @Operation(
      summary = "Add tag to a single channel",
      description =
          "Add the named tag to one channel. "
              + "The caller must belong to the tag's owner group; Admin bypasses this restriction.",
      operationId = "addTagToChannel",
      tags = {"Tag"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Tags added to a single channel",
            content = @Content(schema = @Schema(implementation = TagDto.class))),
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
            description = "Tag-, or Channel-name does not exist",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Tag creational error",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PutMapping("/{tagName}/{channelName}")
  TagDto addSingle(
      @PathVariable("tagName") String tagName, @PathVariable("channelName") String channelName);

  @Operation(
      summary = "Update a tag",
      description =
          "Add the named tag to channels in its payload. Existing channel memberships are retained. "
              + "Changing the tag name or owner requires membership in both old and new owner groups. "
              + "The caller must belong to the tag's owner group; Admin bypasses these restrictions.",
      operationId = "updateTag",
      tags = {"Tag"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Tag updated",
            content = @Content(schema = @Schema(implementation = TagDto.class))),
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
            description = "Tag name does not exist",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Tag update error",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PostMapping("/{tagName}")
  TagDto update(@PathVariable("tagName") String tagName, @RequestBody TagDto tag);

  @Operation(
      summary = "Update multiple tags",
      description =
          "As with Update a tag, add the supplied memberships without removing existing ones. "
              + "The bulk operation retains existing owners and fails if a specified channel does not exist.",
      requestBody =
          @io.swagger.v3.oas.annotations.parameters.RequestBody(
              content =
                  @Content(
                      mediaType = "application/json",
                      examples =
                          @ExampleObject(
                              name = "TagList",
                              value = "[{\"name\":\"foo\",\"owner\":\"admin\",\"channels\":[]}]"))),
      operationId = "updateMultipleTags",
      tags = {"Tag"})
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Tags updated",
            content =
                @Content(array = @ArraySchema(schema = @Schema(implementation = TagDto.class)))),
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
            description = "Tag-, or Channel-name does not exist",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Error while updating tags",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @PostMapping()
  Iterable<TagDto> update(@RequestBody List<TagDto> tags);

  @Operation(
      summary = "Delete a tag",
      description =
          "Remove the named tag from all channels. The caller must belong to the tag's owner group; "
              + "Admin bypasses this restriction.",
      operationId = "deleteTag",
      tags = {"Tag"})
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Tag deleted"),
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
            description = "Tag does not exist",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Tag creational error",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @DeleteMapping("/{tagName}")
  void remove(@PathVariable("tagName") String tagName);

  @Operation(
      summary = "Delete tag from a channel",
      description =
          "Remove the named tag from one channel. "
              + "The caller must belong to the tag's owner group; Admin bypasses this restriction.",
      operationId = "deleteTagFromChannel",
      tags = {"Tag"})
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Tag deleted from the desired channel"),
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
            description = "Tag does not exist",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class))),
        @ApiResponse(
            responseCode = "500",
            description = "Tag creational error",
            content = @Content(schema = @Schema(implementation = ResponseStatusException.class)))
      })
  @DeleteMapping("/{tagName}/{channelName}")
  void removeSingle(
      @PathVariable("tagName") String tagName, @PathVariable("channelName") String channelName);
}
