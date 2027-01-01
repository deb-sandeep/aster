package com.sandy.aster.aihub.service.provider;

import java.util.List;

/** One turn of a conversation. */
public record Message( Role role, String text, List<Image> images ) {

    public enum Role { SYSTEM, USER, ASSISTANT }

    /**
     * @param type Media type, such as image/png
     * @param hash SHA-256 of the image, under which the audit keeps it
     * @param data Base64
     */
    public record Image( String type, String hash, String data ) {
        @Override public String toString() { return type + " " + hash ; }
    }

    public Message { images = images == null ? List.of() : List.copyOf( images ) ; }
}
