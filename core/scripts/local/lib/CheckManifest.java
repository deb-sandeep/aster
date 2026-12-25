import com.sandy.aster.core.manifest.InvalidManifestException;
import com.sandy.aster.core.manifest.Manifest;

import java.nio.file.Path;

/** Run by aster-build, with the application's own libraries. */
public class CheckManifest {

    public static void main( String[] args ) throws Exception {
        try {
            Manifest.read( Path.of( args[ 0 ] ) ) ;
        }
        catch( InvalidManifestException e ) {
            System.err.println( "Invalid app.json: " + e.getMessage() ) ;
            System.exit( 1 ) ;
        }
    }
}
