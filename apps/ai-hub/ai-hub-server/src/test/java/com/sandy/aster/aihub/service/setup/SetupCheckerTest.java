package com.sandy.aster.aihub.service.setup;

import com.sandy.aster.aihub.service.routing.Route;
import com.sandy.aster.aihub.service.setup.AppSetup.ModelUse;
import com.sandy.aster.aihub.service.setup.AppSetup.Root;
import com.sandy.aster.aihub.service.setup.CentralSetup.Gateway;
import com.sandy.aster.aihub.service.setup.CentralSetup.GatewayType;
import com.sandy.aster.aihub.service.setup.CentralSetup.Model;
import com.sandy.aster.aihub.service.setup.CentralSetup.Price;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.sandy.aster.aihub.service.setup.Tier.*;
import static org.assertj.core.api.Assertions.assertThat;

class SetupCheckerTest {

    private static final Price FREE = new Price( BigDecimal.ZERO, BigDecimal.ZERO ) ;
    private static final Price PAID = new Price( BigDecimal.ONE, BigDecimal.TEN ) ;
    private static final Bounds DEFAULT = bounds( LOCAL, Tier.FREE ) ;

    private static final CentralSetup CENTRAL = new CentralSetup(
            Map.of( "studio", new Gateway( GatewayType.OLLAMA, "http://studio:11434", true, false, 5, 60, 2, 0, 0 ),
                    "router", new Gateway( GatewayType.OPENROUTER, "https://router.example", true, true, 5, 60, 0, 0, 0 ) ),
            Map.of( "big", model( "studio", null, null ), "elsewhere", new Model( "studio", "x:cloud", null, true, true, 0, 0, 0, null, null, false, false ),
                    "gratis", model( "router", null, FREE ), "dear", model( "router", null, PAID ) ),
            Map.of( "local", "big" ) ) ;

    private static Model model( String gateway, String id, Price price ) {
        return new Model( gateway, id, null, true, false, 0, 0, 0, null, price, true, true ) ;
    }

    private static ModelUse use( Map<String, List<String>> fallback ) {
        return new ModelUse( true, 1, 60, 1, false, null, null, null, true, false, 0, 0, fallback ) ;
    }

    private static Bounds bounds( Tier... tiers ) {
        return new Bounds( EnumSet.copyOf( List.of( tiers ) ), null, BigDecimal.ZERO, BigDecimal.ZERO, false, false, 10 ) ;
    }

    private static AppSetup app( Root root ) {
        return new AppSetup( Map.of( "default", root ),
                Map.of( "local", use( Map.of( "default", List.of( "gratis", "dear" ) ) ), "gratis", use( Map.of() ), "dear", use( Map.of() ) ) ) ;
    }

    private static Route route( Root root, Bounds bounds ) { return Routes.of( root, app( root ), CENTRAL, bounds ) ; }

    @Test
    void tiersComeFromPlaceAndPrice() {
        assertThat( CENTRAL.tierOf( "big" ) ).isEqualTo( LOCAL ) ;
        assertThat( CENTRAL.tierOf( "gratis" ) ).isEqualTo( Tier.FREE ) ;
        assertThat( CENTRAL.tierOf( "dear" ) ).isEqualTo( Tier.PAID ) ;
        // A cloud model of a local gateway, without a price
        assertThat( CENTRAL.tierOf( "elsewhere" ) ).isEqualTo( Tier.PAID ) ;
    }

    @Test
    void acceptsWhatIsRight() {
        assertThat( SetupChecker.check( CENTRAL ) ).isEmpty() ;
        assertThat( SetupChecker.check( app( new Root( List.of( "big" ), false, 0 ) ), CENTRAL, DEFAULT ) ).isEmpty() ;
    }

    @Test
    void aRouteNeverLeavesTheBounds() {
        Root open = new Root( List.of( "local" ), false, 0 ) ;
        assertThat( route( open, DEFAULT ).reachable() ).containsExactly( "big", "gratis" ) ;
        assertThat( route( open, bounds( Tier.values() ) ).reachable() ).containsExactly( "big", "gratis", "dear" ) ;
        Root closed = new Root( List.of( "local" ), true, 0 ) ;
        assertThat( route( closed, bounds( Tier.values() ) ).reachable() ).containsExactly( "big" ) ;
        assertThat( route( open, bounds( LOCAL ) ).reachable() ).containsExactly( "big" ) ;
    }

    @Test
    void namesThePlaceOfEachMistake() {
        AppSetup app = new AppSetup( Map.of( "r", new Root( List.of( "dear" ), false, 0 ), "s", new Root( List.of( "nobody" ), false, 0 ) ),
                Map.of( "dear", use( Map.of( "sometimes", List.of( "dear" ) ) ) ) ) ;
        assertThat( SetupChecker.check( app, CENTRAL, DEFAULT ) ).containsExactlyInAnyOrder(
                "models.dear.fallback.sometimes isn't a kind of failure",
                "models.dear.fallback.sometimes names the model itself",
                "roots.r has no model that can be used. dear: the application isn't allowed to use it",
                "roots.s.models names 'nobody', which isn't among the models of the application" ) ;
    }

    @Test
    void keepsSpeechAndTextApart() {
        Map<String, Gateway> gateways = new HashMap<>( CENTRAL.gateways() ) ;
        gateways.put( "ears", new Gateway( GatewayType.WHISPER, "http://studio:8178", true, false, 5, 60, 1, 0, 0 ) ) ;
        Map<String, Model> models = new HashMap<>( CENTRAL.models() ) ;
        models.put( "whisper", model( "ears", null, null ) ) ;
        CentralSetup central = new CentralSetup( gateways, models, CENTRAL.aliases() ) ;
        AppSetup mixed = new AppSetup( Map.of( "r", new Root( List.of( "big", "whisper" ), false, 0 ) ),
                Map.of( "big", use( Map.of() ), "whisper", use( Map.of( "default", List.of( "big" ) ) ) ) ) ;
        assertThat( SetupChecker.check( mixed, central, DEFAULT ) ).containsExactlyInAnyOrder(
                "roots.r.models mixes models for speech with models for text", "models.whisper.fallback.default mixes models for speech with models for text" ) ;
        AppSetup first = FirstSetup.of( central, DEFAULT ) ;
        assertThat( SetupChecker.check( first, central, DEFAULT ) ).isEmpty() ;
        assertThat( first.roots().get( "dictation" ).models() ).containsExactly( "whisper" ) ;
        assertThat( first.roots().get( "default" ).models() ).doesNotContain( "whisper" ) ;
    }

    @Test
    void refusesAModelThatIsThereTwice() {
        CentralSetup central = new CentralSetup( CENTRAL.gateways(), Map.of( "a", model( "studio", "x", null ), "b", model( "studio", "x", null ) ),
                Map.of( "a", "b" ) ) ;
        assertThat( SetupChecker.check( central ) ).hasSize( 2 ).anyMatch( p -> p.startsWith( "aliases.a is also" ) ) ;
    }
}
