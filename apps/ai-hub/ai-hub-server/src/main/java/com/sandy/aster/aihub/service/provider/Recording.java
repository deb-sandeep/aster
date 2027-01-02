package com.sandy.aster.aihub.service.provider;

/**
 * Speech that is to be written down.
 *
 * @param type     Media type, such as audio/wav
 * @param hash     SHA-256 of the sound, under which the audit keeps it
 * @param hint     Words that may occur, or the text before. Null if there are none
 * @param language Such as 'en', or 'auto'. Null for that of the gateway
 */
public record Recording( String type, String hash, byte[] bytes, String hint, String language ) {
    @Override public String toString() { return type + " " + hash ; }
}
