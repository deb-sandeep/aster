package com.sandy.aster.aihub.service.ask;

import com.sandy.aster.aihub.service.provider.Message;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

/**
 * A request of an application, checked.
 *
 * @param stored The request as it came, with hashes for images
 * @param images By hash
 */
public record Ask( String root, List<Message> messages, JsonNode schema, Due due, String purpose, String ref, String callerId,
                   Long follows, boolean notModel, String model, boolean fresh, JsonNode stored, Map<String, ImageData> images ) {

    public record ImageData( String type, byte[] bytes ) {}
}
