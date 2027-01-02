package com.sandy.aster.aihub.service.provider;

import com.sandy.aster.aihub.service.provider.Message.Image;
import tools.jackson.databind.node.ObjectNode;

import java.util.Map;
import java.util.function.Function;

/** How one type of gateway is spoken to. */
interface Provider {

    String path() ;

    /** @param images What stands for an image: its content for the gateway, or its hash for the audit */
    ObjectNode body( ModelCall call, Function<Image, String> images ) ;

    /** The body as it is sent. */
    Payload payload( ModelCall call ) ;

    Map<String, String> headers( ModelCall call ) ;

    Answer read( ModelCall call, RawReply reply ) throws CallFailedException ;
}
