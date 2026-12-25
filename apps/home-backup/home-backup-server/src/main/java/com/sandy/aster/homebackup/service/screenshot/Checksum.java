package com.sandy.aster.homebackup.service.screenshot;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

final class Checksum {

    private Checksum() {}

    static String sha256( Path file ) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance( "SHA-256" ) ;
            try( var in = new DigestInputStream( Files.newInputStream( file ), digest ) ) {
                in.transferTo( OutputStream.nullOutputStream() ) ;
            }
            return HexFormat.of().formatHex( digest.digest() ) ;
        }
        catch( NoSuchAlgorithmException e ) {
            throw new IllegalStateException( e ) ;
        }
    }
}
