package com.sandy.aster.meds;

import com.sandy.aster.core.manifest.Manifest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.FileSystemUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Lives through months over HTTP, with the headers the gateway would set. */
@SpringBootTest( webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
                 properties = "aster.home=target/aster-home" )
class MedsServerTest {

    private record Reply( int status, JsonNode body ) {
        JsonNode data() { return body.at( "/data" ) ; }
        String message() { return body.at( "/executionResult/message" ).asString() ; }
    }

    /** Noon of a day that a test chooses. */
    static class TestClock extends Clock {
        LocalDate day = LocalDate.of( 2027, 1, 1 ) ;
        @Override public ZoneId getZone() { return ZoneId.systemDefault() ; }
        @Override public Clock withZone( ZoneId zone ) { return this ; }
        @Override public Instant instant() { return day.atTime( LocalTime.NOON ).atZone( getZone() ).toInstant() ; }
    }

    @TestConfiguration
    static class Config {
        @Bean @Primary
        TestClock testClock() { return new TestClock() ; }
    }

    private static final Path MAILS = Path.of( "target/aster-home/mail/meds-tracker" ) ;

    private static TestDb db ;

    @DynamicPropertySource
    static void database( DynamicPropertyRegistry registry ) throws Exception {
        db = TestDb.fresh( "aster_meds_tracker_test" ) ;
        registry.add( "spring.datasource.url", db::url ) ;
        registry.add( "spring.datasource.username", db::username ) ;
        registry.add( "spring.datasource.password", db::password ) ;
    }

    @AfterAll
    static void dropSchema() throws Exception {
        db.drop() ;
    }

    @LocalServerPort int port ;
    @Autowired ObjectMapper mapper ;
    @Autowired Environment env ;
    @Autowired TestClock clock ;

    private final HttpClient client = HttpClient.newHttpClient() ;

    @BeforeEach
    void empty() throws Exception {
        for( String table : List.of( "stock_entry", "purchase_item", "purchase_order", "regimen", "medicine", "chemical", "person",
                                     "sent_reminder" ) ) {
            db.execute( "DELETE FROM " + table ) ;
        }
        FileSystemUtils.deleteRecursively( MAILS ) ;
        today( "2027-01-01" ) ;
    }

    @Test
    void theManifestMatchesTheServer() throws Exception {
        Manifest manifest = Manifest.read( Path.of( "../app.json" ) ) ;
        assertThat( manifest.id() ).isEqualTo( env.getProperty( "aster.app-id" ) ) ;
        assertThat( Files.readString( Path.of( "src/main/resources/config/application.properties" ) ) )
                .contains( "server.port=" + manifest.server().port() + "\n" ) ;
    }

    /** The gateway lets others in only where a rule says so. */
    @Test
    void onlyManagersGetIn() throws Exception {
        JsonNode api = mapper.readTree( Files.readString( Path.of( "../app.json" ) ) ).at( "/api" ) ;
        assertThat( api.at( "/access" ).asString() ).isEqualTo( "role:manager" ) ;
        assertThat( api.at( "/rules" ).size() ).isEqualTo( 1 ) ;
        assertThat( api.at( "/rules/0/path" ).asString() ).isEqualTo( "/ClientDataStore/Personal/**" ) ;
    }

    @Test
    void aMonth() throws Exception {
        long p1 = person( "P1" ) ;
        long a = medicine( "A", "TABLET", "STRIP", 15 ) ;
        long s = medicine( "S", "SYRUP", "BOTTLE", 200 ) ;
        regimen( p1, a, 1, "2026-12-01" ) ;
        regimen( p1, s, 10, "2026-12-01" ) ;
        count( Map.of( a, 12, s, 130 ) ) ;

        JsonNode plan = get( "/Order/Plan/MONTHLY" ) ;
        assertThat( plan.at( "/orderDate" ).asString() ).isEqualTo( "2027-01-01" ) ;
        assertThat( packs( plan ) ).isEqualTo( List.of( 2, 2 ) ) ;

        // One more bottle than suggested, and then the suggested number again
        assertThat( packs( ok( "PUT", "/Order/Plan/MONTHLY/" + s, Map.of( "packs", 3 ) ) ) ).isEqualTo( List.of( 2, 3 ) ) ;
        assertThat( packs( ok( "PUT", "/Order/Plan/MONTHLY/" + s, Map.of( "packs", 2 ) ) ) ).isEqualTo( List.of( 2, 2 ) ) ;
        ok( "PUT", "/Order/Plan/MONTHLY/" + s, Map.of( "packs", 3 ) ) ;

        assertThat( place( "MONTHLY", "2027-01-01", Map.of( a, 2, s, 2 ) ).status() ).isEqualTo( 409 ) ;
        JsonNode order = place( "MONTHLY", "2027-01-01", Map.of( a, 2, s, 3 ) ).data() ;
        assertThat( order.at( "/state" ).asString() ).isEqualTo( "PLACED" ) ;
        assertThat( order.at( "/expectedOn" ).asString() ).isEqualTo( "2027-01-04" ) ;
        assertThat( place( "MONTHLY", "2027-01-01", Map.of( a, 2, s, 3 ) ).status() ).isEqualTo( 409 ) ;
        assertThat( get( "/Order/Plan/MONTHLY" ).at( "/orderDate" ).asString() ).isEqualTo( "2027-02-01" ) ;
        assertThat( stock( a, "onTheWay" ) ).isEqualTo( 30 ) ;

        today( "2027-01-05" ) ;
        String receive = "/Order/" + order.at( "/id" ).asLong() + "/Receive" ;
        assertThat( call( "manager", "POST", receive, Map.of( "day", "2027-01-04", "packs", Map.of( a, 2 ) ) ).status() ).isEqualTo( 400 ) ;
        assertThat( stock( a, "left" ) ).isEqualTo( 8 ) ;
        // One bottle is missing
        ok( "POST", receive, Map.of( "day", "2027-01-04", "packs", Map.of( a, 2, s, 2 ) ) ) ;
        assertThat( stock( a, "left" ) ).isEqualTo( 38 ) ;
        assertThat( stock( a, "onTheWay" ) ).isEqualTo( 0 ) ;
        assertThat( stock( s, "left" ) ).isEqualTo( 490 ) ;
        assertThat( call( "manager", "POST", receive, Map.of( "day", "2027-01-05", "packs", Map.of( a, 2, s, 2 ) ) ).status() ).isEqualTo( 409 ) ;

        // 12 + 30 - 31 tablets are left then, as in the design
        today( "2027-02-01" ) ;
        JsonNode next = get( "/Order/Plan/MONTHLY" ).at( "/lines/0" ) ;
        assertThat( next.at( "/left" ).asInt() ).isEqualTo( 11 ) ;
        assertThat( next.at( "/packs" ).asInt() ).isEqualTo( 2 ) ;
    }

    @Test
    void aCancelledOrderIsMadeUpFor() throws Exception {
        long a = medicine( "A", "TABLET", "STRIP", 15 ) ;
        regimen( person( "P1" ), a, 1, "2026-12-01" ) ;
        count( Map.of( a, 12 ) ) ;
        long order = place( "MONTHLY", "2027-01-01", Map.of( a, 2 ) ).data().at( "/id" ).asLong() ;
        ok( "POST", "/Order/" + order + "/Cancel", null ) ;
        assertThat( stock( a, "onTheWay" ) ).isZero() ;
        assertThat( get( "/Order/Plan/MONTHLY" ).at( "/orderDate" ).asString() ).isEqualTo( "2027-01-01" ) ;
    }

    @Test
    void theLastOrderPlacedComesFirstWithItsMedicines() throws Exception {
        long a = medicine( "A", "TABLET", "STRIP", 15 ) ;
        long s = medicine( "S", "SYRUP", "BOTTLE", 200 ) ;
        long p1 = person( "P1" ) ;
        regimen( p1, a, 1, "2026-12-01" ) ;
        regimen( p1, s, 10, "2026-12-01" ) ;
        count( Map.of( a, 12, s, 130 ) ) ;
        assertThat( get( "/Order" ).size() ).isZero() ;
        long first = place( "MONTHLY", "2027-01-01", Map.of( a, 2, s, 2 ) ).data().at( "/id" ).asLong() ;
        ok( "POST", "/Order/" + first + "/Cancel", null ) ;
        // Placed later, though it has the same order day
        today( "2027-01-02" ) ;
        ok( "PUT", "/Order/Plan/MONTHLY/" + a, Map.of( "packs", 3 ) ) ;
        ok( "PUT", "/Order/Plan/MONTHLY/" + s, Map.of( "packs", 0 ) ) ;
        long second = place( "MONTHLY", "2027-01-01", Map.of( a, 3 ) ).data().at( "/id" ).asLong() ;
        // A draft isn't an order yet
        ok( "PUT", "/Order/Plan/MONTHLY/Discount", Map.of( "discounted", false ) ) ;

        JsonNode orders = get( "/Order" ) ;
        assertThat( orders.size() ).isEqualTo( 2 ) ;
        assertThat( orders.at( "/0/id" ).asLong() ).isEqualTo( second ) ;
        assertThat( orders.at( "/0/items" ).size() ).isEqualTo( 1 ) ;
        assertThat( orders.at( "/0/items/0/ordered" ).asInt() ).isEqualTo( 3 ) ;
        assertThat( orders.at( "/1/id" ).asLong() ).isEqualTo( first ) ;
        assertThat( orders.at( "/1/items" ).size() ).isEqualTo( 2 ) ;
        assertThat( orders.at( "/1/items/1/name" ).asString() ).isEqualTo( "S" ) ;
    }

    @Test
    void anOrderDayThatWasMissedGivesWayToTheNext() throws Exception {
        today( "2027-01-24" ) ;
        assertThat( get( "/Order/Plan/MONTHLY" ).at( "/orderDate" ).asString() ).isEqualTo( "2027-01-01" ) ;
        today( "2027-01-25" ) ;
        assertThat( get( "/Order/Plan/MONTHLY" ).at( "/orderDate" ).asString() ).isEqualTo( "2027-02-01" ) ;
    }

    @Test
    void anEarlyOrderBringsAMedicineBack() throws Exception {
        today( "2027-01-25" ) ;
        long b = medicine( "B", "TABLET", "STRIP", 15 ) ;
        regimen( person( "P1" ), b, 1, "2026-12-01" ) ;
        count( Map.of( b, 5 ) ) ;
        JsonNode early = get( "/Overview" ).at( "/early" ) ;
        assertThat( packs( early ) ).isEqualTo( List.of( 1 ) ) ;
        assertThat( early.at( "/lines/0/buyBy" ).asString() ).isEqualTo( "2027-01-27" ) ;
        assertThat( place( "EARLY", "2027-02-01", Map.of( b, 1 ) ).status() ).isEqualTo( 200 ) ;
        JsonNode overview = get( "/Overview" ) ;
        assertThat( overview.at( "/early/lines" ).size() ).isZero() ;
        assertThat( overview.at( "/waiting" ).size() ).isEqualTo( 1 ) ;
        // On 1 February: 5 + 15 - 7 are left, and 38 needed
        assertThat( overview.at( "/next/lines/0/left" ).asInt() ).isEqualTo( 13 ) ;
        assertThat( overview.at( "/next/lines/0/packs" ).asInt() ).isEqualTo( 2 ) ;
    }

    @Test
    void eachMailIsSentOnce() throws Exception {
        today( "2027-01-20" ) ;
        long a = medicine( "A <b>", "TABLET", "STRIP", 15 ) ;
        regimen( person( "Asha" ), a, 1, "2026-12-01" ) ;
        count( Map.of( a, 10 ) ) ;
        assertThat( place( "MONTHLY", "2027-01-01", Map.of( a, 1 ) ).status() ).isEqualTo( 200 ) ;
        assertThat( remind() ).isEqualTo( "Nothing to send" ) ;

        today( "2027-01-25" ) ;
        assertThat( remind() ).contains( "did the order arrive", "order on 1 February, in 7 days" ) ;
        assertThat( remind() ).isEqualTo( "Nothing to send" ) ;
        today( "2027-02-01" ) ;
        assertThat( remind() ).isEqualTo( "Sent: Medicines: order today" ) ;
        today( "2027-02-02" ) ;
        assertThat( remind() ).isEqualTo( "Nothing to send" ) ;
        today( "2027-02-03" ) ;
        assertThat( remind() ).isEqualTo( "Sent: Medicines: still not ordered" ) ;
        today( "2027-02-04" ) ;
        assertThat( remind() ).isEqualTo( "Nothing to send" ) ;

        List<String> mails = mails() ;
        assertThat( mails ).hasSize( 4 ).noneMatch( m -> m.contains( "Asha" ) ).noneMatch( m -> m.contains( "<td>A <b>" ) ) ;
        assertThat( mails ).anyMatch( m -> m.contains( "\"order-today/2027-02-01\"" ) && m.contains( "A &lt;b&gt;" )
                                        && m.contains( "strips of 15 tablets" ) && m.contains( ">0 strips<" ) && m.contains( "meds/order" ) ) ;
    }

    @Test
    void whatRunsOutEarlyIsMailedTwice() throws Exception {
        today( "2027-01-08" ) ;
        long a = medicine( "A", "TABLET", "STRIP", 15 ) ;
        regimen( person( "P1" ), a, 1, "2026-12-01" ) ;
        count( Map.of( a, 41 ) ) ;
        // There was nothing to order, so say that January is done
        assertThat( place( "MONTHLY", "2027-01-01", Map.of() ).message() ).isEqualTo( "There is nothing to order" ) ;
        db.execute( "INSERT INTO purchase_order ( kind, order_date, covers_until, state ) VALUES ( 'MONTHLY', '2027-01-01', '2027-02-11', 'RECEIVED' )" ) ;
        assertThat( remind() ).isEqualTo( "Nothing to send" ) ;
        // Lasts until 19 January
        count( Map.of( a, 11 ) ) ;
        assertThat( remind() ).isEqualTo( "Nothing to send" ) ;
        today( "2027-01-09" ) ;
        assertThat( remind() ).isEqualTo( "Sent: Medicines: A runs out early" ) ;
        today( "2027-01-10" ) ;
        assertThat( remind() ).isEqualTo( "Nothing to send" ) ;
        today( "2027-01-16" ) ;
        assertThat( remind() ).isEqualTo( "Sent: Medicines: A runs out early" ) ;
        today( "2027-01-17" ) ;
        assertThat( remind() ).isEqualTo( "Nothing to send" ) ;
        assertThat( mails() ).anyMatch( m -> m.contains( "Please buy it today" ) ) ;
    }

    @Test
    void aNewDoseLeavesThePastAlone() throws Exception {
        long p = person( "P1" ) ;
        long a = medicine( "A", "TABLET", "STRIP", 15 ) ;
        long r = regimen( p, a, 1, "2026-12-01" ) ;
        count( Map.of( a, 30 ) ) ;
        today( "2027-01-11" ) ;
        JsonNode person = ok( "POST", "/Person/Regimen/" + r + "/ChangeDose", dose( a, 2, "2027-01-06" ) ) ;
        assertThat( person.at( "/regimens" ).size() ).isEqualTo( 2 ) ;
        assertThat( person.at( "/regimens/1/endDate" ).asString() ).isEqualTo( "2027-01-05" ) ;
        assertThat( stock( a, "left" ) ).isEqualTo( 15 ) ;
        assertThat( call( "manager", "POST", "/Person/" + p + "/Regimen", dose( a, 1, "2027-01-08" ) ).status() ).isEqualTo( 409 ) ;
    }

    @Test
    void wrongDosesAreRefused() throws Exception {
        long p = person( "P1" ) ;
        long capsule = medicine( "C", "CAPSULE", "STRIP", 10 ) ;
        long tablet = medicine( "T", "TABLET", "STRIP", 10 ) ;
        String path = "/Person/" + p + "/Regimen" ;
        assertThat( call( "manager", "POST", path, dose( capsule, 0.5, "2027-01-01" ) ).message() ).contains( "multiple of 1 capsule" ) ;
        assertThat( call( "manager", "POST", path, dose( tablet, 0.3, "2027-01-01" ) ).status() ).isEqualTo( 400 ) ;
        assertThat( call( "manager", "POST", path, dose( tablet, 0, "2027-01-01" ) ).status() ).isEqualTo( 400 ) ;
        assertThat( call( "manager", "POST", path, Map.of( "medicineId", tablet, "morning", 1, "dayPattern", "WEEKDAYS",
                                                           "startDate", "2027-01-01" ) ).status() ).isEqualTo( 400 ) ;
        for( int wrong : new int[]{ 0, 32 } ) {
            assertThat( call( "manager", "POST", path, Map.of( "medicineId", tablet, "morning", 1, "dayPattern", "MONTHLY",
                                                               "monthDay", wrong, "startDate", "2027-01-01" ) ).status() ).isEqualTo( 400 ) ;
        }
        ok( "POST", path, dose( tablet, 0.25, "2027-01-01" ) ) ;
    }

    @Test
    void whatNobodyTakesCanBeReturnedAndDeleted() throws Exception {
        long p = person( "P1" ) ;
        long a = medicine( "A", "TABLET", "STRIP", 15 ) ;
        long r = regimen( p, a, 1, "2026-12-01" ) ;
        count( Map.of( a, 34 ) ) ;
        assertThat( call( "manager", "DELETE", "/Medicine/" + a, null ).status() ).isEqualTo( 409 ) ;
        ok( "POST", "/Person/Regimen/" + r + "/Stop", Map.of( "day", "2027-01-01" ) ) ;

        today( "2027-01-10" ) ;
        assertThat( get( "/Medicine/" + a ).at( "/medicine/inUse" ).asBoolean() ).isFalse() ;
        assertThat( stock( a, "left" ) ).isEqualTo( 33 ) ;
        Map<String, Object> returned = Map.of( "day", "2027-01-10", "kind", "RETURNED", "amount", 30 ) ;
        ok( "POST", "/Medicine/" + a + "/Stock", returned ) ;
        assertThat( stock( a, "left" ) ).isEqualTo( 3 ) ;
        assertThat( call( "manager", "POST", "/Medicine/" + a + "/Stock", returned ).status() ).isEqualTo( 409 ) ;

        ok( "DELETE", "/Medicine/" + a, null ) ;
        assertThat( get( "/Medicine" ).size() ).isZero() ;
        assertThat( call( "manager", "GET", "/Medicine/" + a, null ).status() ).isEqualTo( 404 ) ;
        assertThat( get( "/Person/" + p ).at( "/regimens/0/medicineName" ).asString() ).isEqualTo( "A" ) ;
    }

    @Test
    void aNewMedicineCanComeWithItsStock() throws Exception {
        // Two strips of 15 and 4.5 tablets
        JsonNode counted = ok( "POST", "/Medicine", Map.of( "medicine", medicineReq( "A", "TABLET", "STRIP", 15 ), "stock", 34.5 ) ) ;
        assertThat( counted.at( "/medicine/left" ).asDouble() ).isEqualTo( 34.5 ) ;
        assertThat( counted.at( "/medicine/lastCounted" ).asString() ).isEqualTo( "2027-01-01" ) ;
        assertThat( counted.at( "/entries" ).size() ).isEqualTo( 1 ) ;

        // Less than one pack, and none at all
        assertThat( ok( "POST", "/Medicine", Map.of( "medicine", medicineReq( "S", "SYRUP", "BOTTLE", 200 ), "stock", 80 ) )
                .at( "/medicine/left" ).asInt() ).isEqualTo( 80 ) ;
        assertThat( ok( "POST", "/Medicine", Map.of( "medicine", medicineReq( "Z", "SPRAY", "UNIT", 120 ), "stock", 0 ) )
                .at( "/medicine/counted" ).asBoolean() ).isTrue() ;
        assertThat( ok( "POST", "/Medicine", Map.of( "medicine", medicineReq( "N", "TABLET", "STRIP", 15 ) ) )
                .at( "/medicine/counted" ).asBoolean() ).isFalse() ;

        // With a wrong count, the medicine isn't added either
        Map<String, Object> wrong = Map.of( "medicine", medicineReq( "W", "TABLET", "STRIP", 15 ), "stock", -1 ) ;
        assertThat( call( "manager", "POST", "/Medicine", wrong ).status() ).isEqualTo( 400 ) ;
        assertThat( get( "/Medicine" ).size() ).isEqualTo( 4 ) ;
    }

    @Test
    void theFormIsFixedOnceThereIsStock() throws Exception {
        long a = medicine( "A", "TABLET", "STRIP", 15 ) ;
        ok( "PUT", "/Medicine/" + a, medicineReq( "A", "CAPSULE", "STRIP", 15 ) ) ;
        count( Map.of( a, 5 ) ) ;
        assertThat( call( "manager", "PUT", "/Medicine/" + a, medicineReq( "A", "TABLET", "STRIP", 15 ) ).status() ).isEqualTo( 409 ) ;
        ok( "PUT", "/Medicine/" + a, medicineReq( "A", "CAPSULE", "BOTTLE", 30 ) ) ;
        assertThat( call( "manager", "POST", "/Medicine", Map.of( "medicine", medicineReq( "a", "CAPSULE", "STRIP", 10 ) ) ).status() ).isEqualTo( 409 ) ;
        assertThat( call( "manager", "POST", "/Medicine", Map.of( "medicine", medicineReq( "B", "CAPSULE", "STRIP", 0 ) ) ).status() ).isEqualTo( 400 ) ;
    }

    @Test
    void stockCanBeAddedWithoutCounting() throws Exception {
        long a = medicine( "A", "TABLET", "STRIP", 15 ) ;
        long b = medicine( "B", "TABLET", "STRIP", 15 ) ;
        regimen( person( "P1" ), a, 1, "2026-12-01" ) ;
        count( Map.of( a, 12 ) ) ;
        today( "2027-01-03" ) ;
        ok( "POST", "/Medicine/Add", Map.of( "day", "2027-01-03", "amounts", Map.of( a, 34.5, b, 15 ) ) ) ;
        JsonNode medicine = get( "/Medicine/" + a ).at( "/medicine" ) ;
        assertThat( medicine.at( "/left" ).asDouble() ).isEqualTo( 44.5 ) ;
        assertThat( medicine.at( "/lastCounted" ).asString() ).isEqualTo( "2027-01-01" ) ;
        // Never counted before
        assertThat( stock( b, "left" ) ).isEqualTo( 15 ) ;

        // All or nothing
        Map<Long, Integer> wrong = Map.of( a, 10, b, 0 ) ;
        assertThat( call( "manager", "POST", "/Medicine/Add", Map.of( "day", "2027-01-03", "amounts", wrong ) ).status() ).isEqualTo( 400 ) ;
        assertThat( get( "/Medicine/" + a ).at( "/medicine/left" ).asDouble() ).isEqualTo( 44.5 ) ;
    }

    @Test
    void aMedicineShowsItsComposition() throws Exception {
        long a = medicine( "A", "TABLET", "STRIP", 15 ) ;
        assertThat( get( "/Medicine/" + a ).at( "/composition" ).size() ).isZero() ;
        assertThat( get( "/Medicine/" + a ).at( "/formFixed" ).asBoolean() ).isFalse() ;
        db.execute( "INSERT INTO chemical ( name, action, mechanism ) VALUES ( 'C1', 'Does', 'Acts' ), ( 'C2', NULL, NULL )" ) ;
        db.execute( "INSERT INTO composition ( medicine_id, chemical_id, strength, strength_unit, per_amount, position )"
                  + " SELECT " + a + ", id, 500, 'MG', 1, 2 FROM chemical WHERE name = 'C1'" ) ;
        db.execute( "INSERT INTO composition ( medicine_id, chemical_id ) SELECT " + a + ", id FROM chemical WHERE name = 'C2'" ) ;

        // Changing the medicine leaves it alone
        JsonNode changed = ok( "PUT", "/Medicine/" + a, priced( "A2", 10, 50 ) ) ;
        assertThat( changed.at( "/formFixed" ).asBoolean() ).isTrue() ;
        JsonNode parts = changed.at( "/composition" ) ;
        assertThat( parts.size() ).isEqualTo( 2 ) ;
        assertThat( parts.at( "/0/name" ).asString() ).isEqualTo( "C2" ) ;
        assertThat( parts.at( "/0/strength" ).isNull() ).isTrue() ;
        assertThat( parts.at( "/1/name" ).asString() ).isEqualTo( "C1" ) ;
        assertThat( parts.at( "/1/strength" ).asDouble() ).isEqualTo( 500 ) ;
        assertThat( parts.at( "/1/strengthUnit" ).asString() ).isEqualTo( "MG" ) ;
        assertThat( parts.at( "/1/perAmount" ).asDouble() ).isEqualTo( 1 ) ;
        assertThat( parts.at( "/1/action" ).asString() ).isEqualTo( "Does" ) ;
        assertThat( parts.at( "/1/mechanism" ).asString() ).isEqualTo( "Acts" ) ;

        medicine( "B", "TABLET", "STRIP", 15 ) ;
        String chemical = "/Chemical/" + parts.at( "/1/chemicalId" ).asLong() ;
        JsonNode c1 = get( chemical ) ;
        assertThat( c1.at( "/name" ).asString() ).isEqualTo( "C1" ) ;
        assertThat( c1.at( "/action" ).asString() ).isEqualTo( "Does" ) ;
        assertThat( c1.at( "/uses" ).size() ).isEqualTo( 1 ) ;
        assertThat( c1.at( "/uses/0/medicine/name" ).asString() ).isEqualTo( "A2" ) ;
        assertThat( c1.at( "/uses/0/strength" ).asDouble() ).isEqualTo( 500 ) ;

        // The composition goes with the medicine. The chemical stays
        ok( "DELETE", "/Medicine/" + a, null ) ;
        assertThat( get( chemical ).at( "/uses" ).size() ).isZero() ;
        assertThat( call( "manager", "GET", "/Chemical/0", null ).status() ).isEqualTo( 404 ) ;
    }

    @Test
    void anOrderKeepsItsPrices() throws Exception {
        long a = medicine( "A", "TABLET", "STRIP", 15 ) ;
        regimen( person( "P1" ), a, 1, "2026-12-01" ) ;
        count( Map.of( a, 12 ) ) ;
        assertThat( get( "/Order/Plan/MONTHLY" ).at( "/lines/0/packPrice" ).isNull() ).isTrue() ;
        ok( "PUT", "/Medicine/" + a, priced( "A", 15, 82.5 ) ) ;
        assertThat( get( "/Order/Plan/MONTHLY" ).at( "/lines/0/packPrice" ).asDouble() ).isEqualTo( 82.5 ) ;
        long order = place( "MONTHLY", "2027-01-01", Map.of( a, 2 ) ).data().at( "/id" ).asLong() ;

        ok( "PUT", "/Medicine/" + a, priced( "A", 15, 90 ) ) ;
        assertThat( get( "/Order/" + order ).at( "/items/0/packPrice" ).asDouble() ).isEqualTo( 82.5 ) ;
        assertThat( get( "/Medicine/" + a ).at( "/medicine/packPrice" ).asDouble() ).isEqualTo( 90 ) ;
        for( double wrong : new double[]{ 0, -5, 1.234 } ) {
            assertThat( call( "manager", "PUT", "/Medicine/" + a, priced( "A", 15, wrong ) ).status() ).isEqualTo( 400 ) ;
        }
    }

    @Test
    void anOrderHasADiscountUnlessItIsSwitchedOff() throws Exception {
        long a = medicine( "A", "TABLET", "STRIP", 15 ) ;
        regimen( person( "P1" ), a, 1, "2026-12-01" ) ;
        count( Map.of( a, 12 ) ) ;
        String discount = "/Order/Plan/MONTHLY/Discount" ;
        assertThat( get( "/Order/Plan/MONTHLY" ).at( "/discountPercent" ).asInt() ).isEqualTo( 10 ) ;
        assertThat( ok( "PUT", discount, Map.of( "discounted", false ) ).at( "/discountPercent" ).asInt() ).isZero() ;
        // It stays off while packs change
        assertThat( ok( "PUT", "/Order/Plan/MONTHLY/" + a, Map.of( "packs", 3 ) ).at( "/discountPercent" ).asInt() ).isZero() ;
        JsonNode without = place( "MONTHLY", "2027-01-01", Map.of( a, 3 ) ).data() ;
        assertThat( without.at( "/discountPercent" ).asInt() ).isZero() ;
        ok( "POST", "/Order/" + without.at( "/id" ).asLong() + "/Cancel", null ) ;

        // The next one begins with it again
        assertThat( get( "/Order/Plan/MONTHLY" ).at( "/discountPercent" ).asInt() ).isEqualTo( 10 ) ;
        assertThat( place( "MONTHLY", "2027-01-01", Map.of( a, 2 ) ).data().at( "/discountPercent" ).asInt() ).isEqualTo( 10 ) ;
        assertThat( call( "manager", "PUT", discount, Map.of() ).status() ).isEqualTo( 400 ) ;
    }

    @Test
    void theMonthlyNeedFollowsTodaysDoses() throws Exception {
        long p1 = person( "P1" ) ;
        long p2 = person( "P2" ) ;
        long a = medicine( "A", "TABLET", "STRIP", 15 ) ;
        long w = medicine( "W", "TABLET", "STRIP", 10 ) ;
        long i = medicine( "I", "TABLET", "STRIP", 10 ) ;
        ok( "PUT", "/Medicine/" + a, priced( "A", 15, 100 ) ) ;
        regimen( p1, a, 1, "2026-12-01" ) ;
        regimen( p2, a, 0.5, "2026-12-01" ) ;
        ok( "POST", "/Person/" + p1 + "/Regimen", Map.of( "medicineId", w, "morning", 1, "dayPattern", "WEEKDAYS",
                                                          "weekdays", List.of( "MON", "THU" ), "startDate", "2026-12-01" ) ) ;
        ok( "POST", "/Person/" + p1 + "/Regimen", Map.of( "medicineId", i, "morning", 1, "dayPattern", "INTERVAL",
                                                          "intervalDays", 3, "startDate", "2026-12-01" ) ) ;
        long m = medicine( "M", "TABLET", "STRIP", 10 ) ;
        JsonNode monthly = ok( "POST", "/Person/" + p2 + "/Regimen", Map.of(
                "medicineId", m, "morning", 2, "dayPattern", "MONTHLY", "monthDay", 5, "startDate", "2026-12-01" ) ) ;
        assertThat( monthly.at( "/regimens" ).valueStream().filter( r -> r.at( "/medicineId" ).asLong() == m )
                           .findFirst().orElseThrow().at( "/monthDay" ).asInt() ).isEqualTo( 5 ) ;
        // Not today: one begins later, and one is over
        regimen( p1, medicine( "L", "TABLET", "STRIP", 10 ), 1, "2027-01-02" ) ;
        long over = regimen( person( "P3" ), medicine( "O", "TABLET", "STRIP", 10 ), 1, "2026-12-01" ) ;
        ok( "POST", "/Person/Regimen/" + over + "/Stop", Map.of( "day", "2026-12-31" ) ) ;

        JsonNode needs = get( "/Need" ) ;
        assertThat( needs.size() ).isEqualTo( 4 ) ;
        assertThat( needs.at( "/0/amount" ).asDouble() ).isEqualTo( 45 ) ;
        assertThat( needs.at( "/0/packPrice" ).asDouble() ).isEqualTo( 100 ) ;
        assertThat( needs.at( "/0/takenBy" ).size() ).isEqualTo( 2 ) ;
        assertThat( needs.at( "/1/amount" ).asDouble() ).isEqualTo( 10 ) ;
        assertThat( needs.at( "/2/amount" ).asDouble() ).isEqualTo( 2 ) ;
        assertThat( needs.at( "/3/amount" ).asDouble() ).isEqualTo( 8.57 ) ;
    }

    @Test
    void aWrongEntryCanBeDeleted() throws Exception {
        long a = medicine( "A", "TABLET", "STRIP", 15 ) ;
        count( Map.of( a, 5 ) ) ;
        count( Map.of( a, 50 ) ) ;
        long entry = get( "/Medicine/" + a ).at( "/entries/0/id" ).asLong() ;
        ok( "DELETE", "/Medicine/" + a + "/Stock/" + entry, null ) ;
        assertThat( stock( a, "left" ) ).isEqualTo( 5 ) ;
        assertThat( call( "manager", "POST", "/Medicine/Count", Map.of( "day", "2027-01-02", "amounts", Map.of( a, 5 ) ) ).status() ).isEqualTo( 400 ) ;
    }

    @Test
    void theOrderDayCanChange() throws Exception {
        try {
            ok( "PUT", "/Order/Settings", schedule( 5 ) ) ;
            assertThat( get( "/Order/Settings" ).at( "/orderDay" ).asInt() ).isEqualTo( 5 ) ;
            assertThat( get( "/Order/Plan/MONTHLY" ).at( "/orderDate" ).asString() ).isEqualTo( "2027-01-05" ) ;
            assertThat( call( "manager", "PUT", "/Order/Settings", schedule( 29 ) ).status() ).isEqualTo( 400 ) ;
        }
        finally {
            ok( "PUT", "/Order/Settings", schedule( 1 ) ) ;
        }
    }

    // ---------------- Helpers ------------------------------------------------

    private void today( String day ) {
        clock.day = LocalDate.parse( day ) ;
    }

    private Map<String, Object> schedule( int day ) {
        return Map.of( "orderDay", day, "deliveryDays", 3, "marginDays", 7, "noticeDays", 7 ) ;
    }

    private long person( String name ) throws Exception {
        return ok( "POST", "/Person", Map.of( "name", name ) ).at( "/id" ).asLong() ;
    }

    private Map<String, Object> medicineReq( String name, String form, String pack, int size ) {
        return Map.of( "name", name, "form", form, "packType", pack, "packSize", size ) ;
    }

    private Map<String, Object> priced( String name, int size, double price ) {
        return Map.of( "name", name, "form", "TABLET", "packType", "STRIP", "packSize", size, "packPrice", price ) ;
    }

    private long medicine( String name, String form, String pack, int size ) throws Exception {
        return ok( "POST", "/Medicine", Map.of( "medicine", medicineReq( name, form, pack, size ) ) ).at( "/medicine/id" ).asLong() ;
    }

    private Map<String, Object> dose( long medicine, double dose, String start ) {
        return Map.of( "medicineId", medicine, "morning", dose, "dayPattern", "DAILY", "startDate", start ) ;
    }

    private long regimen( long person, long medicine, double dose, String start ) throws Exception {
        return ok( "POST", "/Person/" + person + "/Regimen", dose( medicine, dose, start ) ).at( "/regimens/0/id" ).asLong() ;
    }

    private void count( Map<Long, Integer> amounts ) throws Exception {
        ok( "POST", "/Medicine/Count", Map.of( "day", clock.day.toString(), "amounts", amounts ) ) ;
    }

    private int stock( long medicine, String field ) throws Exception {
        return get( "/Medicine/" + medicine ).at( "/medicine/" + field ).asInt() ;
    }

    private List<Integer> packs( JsonNode plan ) {
        List<Integer> packs = new ArrayList<>() ;
        plan.at( "/lines" ).forEach( l -> packs.add( l.at( "/packs" ).asInt() ) ) ;
        return packs ;
    }

    private Reply place( String kind, String orderDate, Map<Long, Integer> packs ) throws Exception {
        return call( "manager", "POST", "/Order/Plan/" + kind + "/Place", Map.of( "orderDate", orderDate, "packs", packs ) ) ;
    }

    private String remind() throws Exception {
        long id = ok( "POST", "/Job/reminders/Run", null ).asLong() ;
        for( int i = 0; i < 100; i++ ) {
            JsonNode run = get( "/Job/Run/" + id ) ;
            if( !run.at( "/result" ).asString().equals( "RUNNING" ) ) {
                assertThat( run.at( "/result" ).asString() ).isEqualTo( "SUCCESS" ) ;
                return run.at( "/remarks" ).asString() ;
            }
            Thread.sleep( 50 ) ;
        }
        throw new AssertionError( "The run didn't end" ) ;
    }

    private List<String> mails() throws Exception {
        List<String> all = new ArrayList<>() ;
        try( var folders = Files.list( MAILS ) ) {
            for( Path f : folders.toList() ) all.add( Files.readString( f.resolve( "mail.json" ) ) ) ;
        }
        return all ;
    }

    private JsonNode get( String path ) throws Exception {
        return ok( "GET", path, null ) ;
    }

    private JsonNode ok( String method, String path, Object body ) throws Exception {
        Reply reply = call( "manager", method, path, body ) ;
        assertThat( reply.status() ).as( method + " " + path + ": " + reply.message() ).isEqualTo( 200 ) ;
        return reply.data() ;
    }

    /** @param roles Null for a guest */
    private Reply call( String roles, String method, String path, Object body ) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder( URI.create( "http://127.0.0.1:" + port + path ) )
                .header( "Content-Type", "application/json" )
                .method( method, body == null ? HttpRequest.BodyPublishers.noBody()
                                              : HttpRequest.BodyPublishers.ofString( mapper.writeValueAsString( body ) ) ) ;
        if( roles != null ) {
            b.header( "X-Aster-User-Id", "1" ).header( "X-Aster-User", "tester" ).header( "X-Aster-Roles", roles ) ;
        }
        HttpResponse<String> r = client.send( b.build(), HttpResponse.BodyHandlers.ofString() ) ;
        return new Reply( r.statusCode(), mapper.readTree( r.body() ) ) ;
    }
}
