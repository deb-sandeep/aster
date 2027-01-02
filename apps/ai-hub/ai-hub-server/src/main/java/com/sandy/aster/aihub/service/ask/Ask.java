package com.sandy.aster.aihub.service.ask;

import com.sandy.aster.aihub.service.provider.Recording;
import com.sandy.aster.aihub.service.setup.Needs;
import com.sandy.aster.aihub.service.provider.Message;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

/**
 * A request of an application, checked.
 *
 * @param stored The request as it came, with hashes for images
 * @param images    By hash. Also the recording, which the audit keeps in the same way
 * @param recording Speech to write down. Null for a question to a model
 */
public record Ask( String root, List<Message> messages, JsonNode schema, Due due, String purpose, String ref, String callerId,
                   Long follows, boolean notModel, String model, boolean fresh, JsonNode stored, Map<String, ImageData> images, Recording recording ) {

    public Needs needs() { return recording != null ? Needs.SPEECH : images.isEmpty() ? Needs.TEXT : Needs.IMAGES ; }

    public record ImageData( String type, byte[] bytes ) {}
}
