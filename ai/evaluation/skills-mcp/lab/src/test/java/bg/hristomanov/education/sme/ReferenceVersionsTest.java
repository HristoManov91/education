package bg.hristomanov.education.sme;

import java.nio.file.*;
import java.net.URLClassLoader;
import java.util.*;
import java.util.jar.*;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.sme.ReferenceVersions.*;

class ReferenceVersionsTest {
    @TempDir Path temp;
    static final String XML=resource("/fixtures/maven-metadata.xml");
    @Test void actualMavenOrderingSeparatesGaFromPreview(){
        var v=parse(XML);assertEquals("1.10.0",latest(v,Channel.RELEASE));assertEquals("1.11.0-M1",latest(v,Channel.ANY));
        assertEquals("2.0.0",latest(List.of("2.0.0-rc1","2.0.0","1.99.0"),Channel.ANY));
        assertFalse(release("2.0.0-SNAPSHOT"));assertFalse(release("2.0.0.Beta2"));assertTrue(release("2.0.0.Final"));
    }
    @Test void unknownQualifierAndMissingReleaseDoNotBecomeLatest(){
        assertThrows(IllegalArgumentException.class,()->latest(List.of("2.0.0-surprise","1.0.0"),Channel.RELEASE));
        assertThrows(IllegalArgumentException.class,()->latest(List.of("2.0.0-M1"),Channel.RELEASE));
        assertThrows(IllegalArgumentException.class,()->latest(List.of(),Channel.ANY));
    }
    @Test void independentSnapshotDriftFailsBeforeComparison(){
        String frozen=FROZEN_METADATA;verifyFrozen(frozen,"1.10.0","1.11.0-M1",XML);
        String tasks=resource("/fixtures/tasks.tsv");verifyDataset(XML,tasks);
        assertThrows(IllegalStateException.class,()->verifyDataset(XML,tasks.replace("ABSENT","PRESENT")));
        String changed=XML.replace("</versions>","<version>1.12.0</version></versions>");
        assertThrows(IllegalStateException.class,()->verifyFrozen(frozen,"1.10.0","1.11.0-M1",changed));
        assertThrows(IllegalStateException.class,()->verifyFrozen(frozen,"1.2.0","1.11.0-M1",XML));
    }
    @Test void xmlWithExternalEntityAndDuplicatesRejected(){
        assertThrows(IllegalArgumentException.class,()->parse("<!DOCTYPE metadata [<!ENTITY x SYSTEM 'file:///etc/passwd'>]><metadata><version>&x;</version></metadata>"));
        assertThrows(IllegalArgumentException.class,()->parse("<metadata><version>1.0.0</version><version>1.0.0</version></metadata>"));
    }
    Path jar(String name,List<String> classes)throws Exception{
        Path dir=Files.createDirectory(temp.resolve(name)),out=Files.createDirectory(dir.resolve("classes"));
        var args=new ArrayList<>(List.of("-d",out.toString()));
        for(String cls:classes){
            Path source=dir.resolve(cls+".java");Files.writeString(source,resource("/fixtures/jars/"+name+"/"+cls+".java.txt"));args.add(source.toString());
        }
        assertEquals(0,ToolProvider.getSystemJavaCompiler().run(null,null,null,args.toArray(String[]::new)));
        Path jar=dir.resolve("docs.jar");
        try(var stream=new JarOutputStream(Files.newOutputStream(jar));var files=Files.walk(out)){
            for(Path file:files.filter(Files::isRegularFile).toList()){
                stream.putNextEntry(new JarEntry(out.relativize(file).toString().replace('\\','/')));Files.copy(file,stream);stream.closeEntry();
            }
        }
        return jar;
    }
    @Test void actualIndependentFixtureJarSignaturesRejectInventedApiWithoutInitializing()throws Exception{
        try(var stable=new URLClassLoader(new java.net.URL[]{jar("stable",List.of("StableApi")).toUri().toURL()},ClassLoader.getPlatformClassLoader());
            var preview=new URLClassLoader(new java.net.URL[]{jar("preview",List.of("StableApi","PreviewApi")).toUri().toURL()},ClassLoader.getPlatformClassLoader())){
            var cls=Class.forName("fixture.api.StableApi",false,stable);
            assertEquals(String.class,cls.getMethod("read").getReturnType());
            assertThrows(NoSuchMethodException.class,()->cls.getMethod("rubric"));
            assertThrows(ClassNotFoundException.class,()->Class.forName("fixture.api.PreviewApi",false,stable));
            assertEquals(String.class,Class.forName("fixture.api.PreviewApi",false,preview).getMethod("render").getReturnType());
            // Independent code and binary reference: not derived from MCP response.
            assertEquals("edu.fixture:docs:1.10.0|StableApi|rubric()|ABSENT",FixtureCatalog.lookup("StableApi","RELEASE","rubric()"));
        }
    }
}
