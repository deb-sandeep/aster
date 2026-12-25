package com.sandy.aster.core.manifest.internal;

import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import com.sandy.aster.core.manifest.InvalidManifestException;
import com.sandy.aster.core.manifest.Manifest;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Checks a manifest against the schema, then for what a schema can't express. */
public final class ManifestReader {

    private static final String SCHEMA_FILE = "/aster/app.schema.json" ;
    private static final String ROLE = "role:" ;

    // A repeated key would otherwise silently replace the first one
    private static final JsonMapper MAPPER = JsonMapper.builder(
            JsonFactory.builder().enable( StreamReadFeature.STRICT_DUPLICATE_DETECTION ).build() ).build() ;

    private static final Schema SCHEMA = loadSchema() ;

    private ManifestReader() {}

    public static Manifest parse( String json ) {
        JsonNode tree ;
        try {
            tree = MAPPER.readTree( json ) ;
        }
        catch( JacksonException e ) {
            throw new InvalidManifestException( List.of( "not valid JSON: " + e.getOriginalMessage() ) ) ;
        }

        List<String> problems = SCHEMA.validate( tree ).stream()
                .map( e -> e.getInstanceLocation() + ": " + e.getMessage() ).toList() ;
        if( problems.isEmpty() ) {
            Manifest manifest = MAPPER.treeToValue( tree, Manifest.class ) ;
            problems = findConflicts( manifest ) ;
            if( problems.isEmpty() ) return manifest ;
        }
        throw new InvalidManifestException( problems ) ;
    }

    private static List<String> findConflicts( Manifest m ) {
        List<String> problems = new ArrayList<>() ;

        Set<String> spaIds = new HashSet<>() ;
        for( Manifest.Spa spa : m.spas() ) {
            if( !spaIds.add( spa.id() ) ) {
                problems.add( "SPA id '" + spa.id() + "' is used twice" ) ;
            }
            checkRole( m, spa.access(), "SPA " + spa.id(), problems ) ;
        }
        Set<String> pages = new HashSet<>() ;
        for( Manifest.Tile tile : m.tiles() ) {
            String page = tile.spa() + tile.path() ;
            if( !spaIds.contains( tile.spa() ) ) {
                problems.add( "Tile '" + tile.name() + "' names an unknown SPA '" + tile.spa() + "'" ) ;
            }
            if( !pages.add( page ) ) {
                problems.add( "Two tiles open " + page ) ;
            }
            if( tile.access() != null ) checkRole( m, tile.access(), "Tile " + tile.name(), problems ) ;
        }
        if( m.api() != null ) {
            checkRole( m, m.api().access(), "api.access", problems ) ;
            for( Manifest.Rule rule : m.api().rules() ) {
                checkRole( m, rule.access(), "API rule " + rule.path(), problems ) ;
            }
        }
        return problems ;
    }

    private static void checkRole( Manifest m, String access, String where, List<String> problems ) {
        if( access.startsWith( ROLE ) && !m.roles().contains( access.substring( ROLE.length() ) ) ) {
            problems.add( where + " needs '" + access + "', which isn't listed in roles" ) ;
        }
    }

    private static Schema loadSchema() {
        try( InputStream in = ManifestReader.class.getResourceAsStream( SCHEMA_FILE ) ) {
            return SchemaRegistry.withDefaultDialect( SpecificationVersion.DRAFT_2020_12 )
                                 .getSchema( MAPPER.readTree( in ) ) ;
        }
        catch( IOException e ) {
            throw new UncheckedIOException( e ) ;
        }
    }
}
