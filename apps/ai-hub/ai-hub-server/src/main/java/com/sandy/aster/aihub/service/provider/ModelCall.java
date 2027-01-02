package com.sandy.aster.aihub.service.provider;

import com.sandy.aster.aihub.service.setup.AppSetup.ModelUse;
import com.sandy.aster.aihub.service.setup.CentralSetup.Gateway;
import com.sandy.aster.aihub.service.setup.CentralSetup.Model;
import tools.jackson.databind.JsonNode;

import java.util.List;

/**
 * One request to one model.
 *
 * @param modelId What the gateway calls the model
 * @param apiKey  Null if the gateway needs none
 * @param recording Null unless speech is to be written down. There are no messages then
 * @param schema  Null if the reply is free text
 */
public record ModelCall( Gateway gateway, String apiKey, Model model, String modelId, ModelUse use, List<Message> messages,
                         JsonNode schema, Recording recording ) {

    /** Never the key, wherever this is logged. */
    @Override public String toString() { return "call to " + modelId ; }
}
