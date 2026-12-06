package bg.hristomanov.education.sme;

import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.xml.sax.InputSource;
import org.apache.maven.artifact.versioning.ComparableVersion;

public final class ReferenceVersions {
    public static final String FROZEN_METADATA="41103d5910a745769d3aac3664eda523b55b1234396902bbc46ac62bc4dc5ef9";
    public static final String FROZEN_TASKS="6508e60ac068746164fdf5857b59ad866dbdd2c5b3a231800efd2137333f75b3";
    public static final String FROZEN_SNAPSHOT="9e677567ac7d3dbe55cece1072f20d195df810e1db9bcfd790b8cd18c196035e";
    public static void verifyDataset(String metadata,String tasks){
        verifyFrozen(FROZEN_METADATA,"1.10.0","1.11.0-M1",metadata);
        if(!digest(tasks).equals(FROZEN_TASKS)||!digest(metadata+tasks).equals(FROZEN_SNAPSHOT))
            throw new IllegalStateException("Task references changed");
    }
    public enum Channel { RELEASE, ANY }
    private static final String RELEASE="[0-9]+(?:\\.[0-9]+)+(?:[.-](?i:final|ga|release))?";
    private static final String PREVIEW="[0-9]+(?:\\.[0-9]+)+[.-](?i:alpha|beta|milestone|m|rc|cr|snapshot|preview)(?:[.-]?[0-9]+)?";
    public static boolean release(String v){
        if(v!=null&&v.matches(RELEASE))return true;
        if(v!=null&&v.matches(PREVIEW))return false;
        throw new IllegalArgumentException("Unclassified version");
    }
    public static String latest(List<String> versions,Channel channel){
        Objects.requireNonNull(channel);
        if(versions==null||versions.isEmpty())throw new IllegalArgumentException("Empty metadata");
        versions.forEach(ReferenceVersions::release);
        return versions.stream().filter(v->channel==Channel.ANY||release(v))
            .max(Comparator.comparing(ComparableVersion::new).thenComparing(Comparator.naturalOrder()))
            .orElseThrow(()->new IllegalArgumentException("No version for channel"));
    }
    public static List<String> parse(String xml){
        if(xml==null||xml.length()>100000)throw new IllegalArgumentException("Metadata size");
        try{
            var factory=DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING,true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD,"");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");
            var document=factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
            var nodes=document.getElementsByTagName("version");
            var versions=new ArrayList<String>();
            for(int i=0;i<nodes.getLength();i++)versions.add(nodes.item(i).getTextContent().trim());
            if(versions.isEmpty()||new HashSet<>(versions).size()!=versions.size())throw new IllegalArgumentException("Empty or duplicate metadata");
            versions.forEach(ReferenceVersions::release);
            return List.copyOf(versions);
        }catch(Exception e){throw new IllegalArgumentException("Invalid version metadata",e);}
    }
    public static String resource(String path){
        try(var in=ReferenceVersions.class.getResourceAsStream(path)){
            return new String(Objects.requireNonNull(in).readAllBytes(),StandardCharsets.UTF_8);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    public static String digest(String value){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    public static void verifyFrozen(String expectedHash,String expectedRelease,String expectedAny,String xml){
        var versions=parse(xml);
        if(!digest(xml).equals(expectedHash)||!latest(versions,Channel.RELEASE).equals(expectedRelease)||!latest(versions,Channel.ANY).equals(expectedAny))
            throw new IllegalStateException("Reference stale or changed");
    }
}
