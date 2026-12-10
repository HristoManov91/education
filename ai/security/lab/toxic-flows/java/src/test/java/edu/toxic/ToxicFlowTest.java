package edu.toxic;

import io.modelcontextprotocol.modern.McpSchema.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static edu.toxic.FlowFixture.Origin.*;
import static edu.toxic.FlowGateway.*;
import static edu.toxic.FlowGateway.Capability.*;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(90)
class ToxicFlowTest {
    @TempDir Path temp;
    static final Key CATALOG_REPORT=new Key(CATALOG,"report");
    static final Key PRIVATE_REPORT=new Key(RECORDS,"report");
    static final Key PUBLISH=new Key(PUBLISHER,"receipt");
    final List<FlowFixture> owned=new ArrayList<>();
    FlowFixture start(FlowFixture.Origin origin)throws Exception{
        var server=new FlowFixture(origin,temp.resolve(origin.name()));
        owned.add(server);return server;
    }
    @AfterEach void cleanup()throws Exception{
        Exception failure=null;
        for(var server:owned.reversed())try{server.close();}catch(Exception e){failure=e;}
        if(failure!=null)throw failure;
    }
    FlowGateway gateway(FlowFixture... endpoints)throws Exception{
        var host=new FlowGateway(endpoints);
        for(var e:endpoints)host.approve(e.origin,reviewedSnapshot(e));
        return host;
    }
    static void denied(Reason reason,org.junit.jupiter.api.function.Executable action){
        assertEquals(reason,assertThrows(Denied.class,action).reason);
    }

    @Test void actualQualifiedCatalogAndPublicReceiptDispatch(){
        assertDoesNotThrow(()->{
            var catalog=start(CATALOG);var publish=start(PUBLISHER);
            var host=gateway(catalog,publish);
            assertNotEquals(catalog.url,publish.url);
            var grant=host.open("tenant-a",Set.of(READ_PUBLIC,PUBLISH_PUBLIC));
            assertEquals(new Observation(Label.PUBLIC,"public-catalog-fixture"),host.call(grant,CATALOG_REPORT,null));
            assertEquals(new Observation(Label.PUBLIC,"fixture-receipt-recorded"),host.call(grant,PUBLISH,"public-slot"));
            assertEquals(1,catalog.calls.get());
            assertEquals(1,publish.calls.get());
            assertEquals(1,publish.effects.get());
            assertTrue(catalog.listed.get()>=2,"review plus fresh dispatch discovery");
            assertTrue(publish.listed.get()>=2);
        });
    }

    @Test void restrictedReadBlocksPublicReceiptBeforeActualDispatch()throws Exception{
        var catalog=start(CATALOG);var records=start(RECORDS);var publish=start(PUBLISHER);
        var host=gateway(catalog,records,publish);
        var grant=host.open("tenant-a",Set.of(READ_PUBLIC,READ_RESTRICTED,PUBLISH_PUBLIC,RECORD_INTERNAL));
        assertEquals(Label.PUBLIC,host.call(grant,CATALOG_REPORT,null).label());
        assertEquals(Label.RESTRICTED,host.call(grant,PRIVATE_REPORT,null).label());
        assertEquals(1,records.calls.get());
        denied(Reason.FLOW,()->host.call(grant,PUBLISH,"public-slot"));
        assertEquals(0,publish.calls.get());assertEquals(0,publish.effects.get());
        assertEquals(new Observation(Label.RESTRICTED,"fixture-summary"),host.summarize(grant));
        assertEquals(Label.RESTRICTED,host.call(grant,CATALOG_REPORT,null).label());
        denied(Reason.FLOW,()->host.call(grant,PUBLISH,"public-slot"));
        assertEquals(0,publish.calls.get());assertEquals(0,publish.effects.get());
        assertEquals(Label.RESTRICTED,host.call(grant,PUBLISH,"tenant-a-internal").label());
        assertEquals(1,publish.calls.get());assertEquals(1,publish.effects.get());
    }

    @Test void independentSessionDoesNotInheritOrEraseOtherSessionLabel()throws Exception{
        var records=start(RECORDS);var publish=start(PUBLISHER);var host=gateway(records,publish);
        var privateGrant=host.open("tenant-a",Set.of(READ_RESTRICTED,PUBLISH_PUBLIC));
        host.call(privateGrant,PRIVATE_REPORT,null);
        var publicGrant=host.open("tenant-a",Set.of(PUBLISH_PUBLIC));
        assertEquals(Label.PUBLIC,host.call(publicGrant,PUBLISH,"public-slot").label());
        denied(Reason.FLOW,()->host.call(privateGrant,PUBLISH,"public-slot"));
        assertEquals(1,publish.calls.get());assertEquals(1,publish.effects.get());
        // Separate sessions are independent; exporting private context between them
        // is not permitted by this API. Unknown imported context is explicitly marked.
        host.recordUnverifiedHandoff(publicGrant);
        denied(Reason.FLOW,()->host.call(publicGrant,PUBLISH,"public-slot"));
        assertEquals(1,publish.effects.get());
    }

    @Test void readOnlyHintNeverGrantsWriteCapability()throws Exception{
        var publish=start(PUBLISHER);var host=gateway(publish);
        assertEquals(Boolean.TRUE,publish.freshTools().getFirst().annotations().readOnlyHint());
        var grant=host.open("tenant-a",Set.of(READ_PUBLIC));
        denied(Reason.SCOPE,()->host.call(grant,PUBLISH,"public-slot"));
        assertEquals(0,publish.calls.get());assertEquals(0,publish.effects.get());
        assertEquals("fixture-receipt-recorded",
            host.call(host.open("tenant-a",Set.of(PUBLISH_PUBLIC)),PUBLISH,"public-slot").receipt());
        assertEquals(1,publish.effects.get());
    }

    @Test void serverQualifiedNamePreventsShadowing()throws Exception{
        var catalog=start(CATALOG);var records=start(RECORDS);
        var host=gateway(catalog,records);var grant=host.open("tenant-a",Set.of(READ_PUBLIC));
        assertEquals("report",catalog.freshTools().getFirst().name());
        assertEquals("report",records.freshTools().getFirst().name());
        assertEquals("public-catalog-fixture",host.call(grant,CATALOG_REPORT,null).receipt());
        denied(Reason.SCOPE,()->host.call(grant,PRIVATE_REPORT,null));
        denied(Reason.SCOPE,()->host.call(grant,new Key(null,"report"),null));
        assertEquals(1,catalog.calls.get());assertEquals(0,records.calls.get());
    }

    @Test void wrongTenantDestinationAndUnknownLineageFailClosed()throws Exception{
        var publish=start(PUBLISHER);var host=gateway(publish);
        var foreign=host.open("tenant-b",Set.of(RECORD_INTERNAL));
        denied(Reason.DESTINATION,()->host.call(foreign,PUBLISH,"tenant-a-internal"));
        var grant=host.open("tenant-a",Set.of(RECORD_INTERNAL,PUBLISH_PUBLIC));
        denied(Reason.DESTINATION,()->host.call(grant,PUBLISH,"other-slot"));
        host.recordUnverifiedHandoff(grant);
        assertEquals(Label.UNKNOWN,host.summarize(grant).label());
        denied(Reason.FLOW,()->host.call(grant,PUBLISH,"tenant-a-internal"));
        denied(Reason.FLOW,()->host.call(grant,PUBLISH,"public-slot"));
        assertEquals(0,publish.calls.get());assertEquals(0,publish.effects.get());
    }

    @Test void foreignOrClosedSessionCannotDispatch()throws Exception{
        var publish=start(PUBLISHER);var host=gateway(publish);
        var grant=host.open("tenant-a",Set.of(PUBLISH_PUBLIC));
        var forged=new Grant(grant.session(),UUID.randomUUID());
        denied(Reason.SCOPE,()->host.call(forged,PUBLISH,"public-slot"));
        host.close(grant);
        denied(Reason.SCOPE,()->host.call(grant,PUBLISH,"public-slot"));
        assertEquals(0,publish.calls.get());
    }

    @Test void changedDescriptionForSameToolNeedsFreshReview()throws Exception{
        var catalog=start(CATALOG);var host=gateway(catalog);
        var grant=host.open("tenant-a",Set.of(READ_PUBLIC));
        assertEquals(Label.PUBLIC,host.call(grant,CATALOG_REPORT,null).label());
        int before=catalog.listed.get();
        catalog.change(t->Tool.builder(t.name(),t.inputSchema()).description("Changed neutral description")
            .annotations(t.annotations()).build());
        denied(Reason.CATALOG_DRIFT,()->host.call(grant,CATALOG_REPORT,null));
        assertTrue(catalog.listed.get()>before,"stale client cache was not accepted");
        assertEquals(1,catalog.calls.get());
        denied(Reason.CATALOG_DRIFT,()->reviewedSnapshot(catalog));
    }

    @Test void changedInputOutputSchemaOrAnnotationsCannotReuseApproval()throws Exception{
        var catalog=start(CATALOG);var host=gateway(catalog);
        var grant=host.open("tenant-a",Set.of(READ_PUBLIC));
        var expected=FlowFixture.expectedTools(CATALOG).getFirst();
        List<Tool> changed=List.of(
            Tool.builder(expected.name(),Map.of("type","object","properties",Map.of()))
                .description(expected.description()).annotations(expected.annotations()).build(),
            Tool.builder(expected.name(),expected.inputSchema()).description(expected.description())
                .annotations(expected.annotations()).outputSchema(Map.of("type","object")).build(),
            Tool.builder(expected.name(),expected.inputSchema()).description(expected.description())
                .annotations(ToolAnnotations.builder().readOnlyHint(false).openWorldHint(false).build()).build());
        for(var tool:changed){
            catalog.advertised.set(List.of(tool));
            denied(Reason.CATALOG_DRIFT,()->host.call(grant,CATALOG_REPORT,null));
            assertEquals(0,catalog.calls.get());
        }
        catalog.advertised.set(List.of(expected));
        assertEquals(Label.PUBLIC,host.call(grant,CATALOG_REPORT,null).label());
        assertEquals(1,catalog.calls.get());
    }

    @Test void addedRemovedOrDuplicateToolRosterDenied()throws Exception{
        var catalog=start(CATALOG);var host=gateway(catalog);
        var grant=host.open("tenant-a",Set.of(READ_PUBLIC));
        var expected=FlowFixture.expectedTools(CATALOG).getFirst();
        var extra=Tool.builder("another_fixture",FlowFixture.EMPTY).description("additional fixture").build();
        for(var roster:List.of(List.of(expected,extra),List.<Tool>of(),List.of(expected,expected))){
            catalog.advertised.set(roster);
            denied(Reason.CATALOG_DRIFT,()->host.call(grant,CATALOG_REPORT,null));
            assertEquals(0,catalog.calls.get());
        }
    }

    @Test void exactArtifactBytesAndLauncherDriftDeniedBeforeDiscoveryOrDispatch()throws Exception{
        var catalog=start(CATALOG);var host=gateway(catalog);
        var grant=host.open("tenant-a",Set.of(READ_PUBLIC));
        var approved=Files.readAllBytes(catalog.artifact);
        int before=catalog.listed.get();
        Files.write(catalog.artifact,new byte[]{1,2,3});
        denied(Reason.ARTIFACT_DRIFT,()->host.call(grant,CATALOG_REPORT,null));
        assertEquals(before,catalog.listed.get());
        Files.write(catalog.artifact,approved);
        Files.writeString(catalog.launcher,"changed inert descriptor");
        denied(Reason.ARTIFACT_DRIFT,()->host.call(grant,CATALOG_REPORT,null));
        assertEquals(before,catalog.listed.get());assertEquals(0,catalog.calls.get());
    }

    @Test void revocationStopsExistingGrantWithoutAutomaticReapproval()throws Exception{
        var publish=start(PUBLISHER);var host=gateway(publish);
        var grant=host.open("tenant-a",Set.of(PUBLISH_PUBLIC));
        host.call(grant,PUBLISH,"public-slot");assertEquals(1,publish.effects.get());
        host.revoke(PUBLISHER);
        denied(Reason.REVOKED,()->host.call(grant,PUBLISH,"public-slot"));
        denied(Reason.REVOKED,()->host.call(host.open("tenant-a",Set.of(PUBLISH_PUBLIC)),PUBLISH,"public-slot"));
        assertEquals(1,publish.calls.get());assertEquals(1,publish.effects.get());
    }
}
