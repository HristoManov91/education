package edu.legacy;

import org.springframework.graphql.data.method.annotation.*;
import org.springframework.stereotype.Controller;
import tools.jackson.databind.json.JsonMapper;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

@Controller
public final class ClinicFacade {
    public record Owner(String id, String name) {}
    final URI legacy;
    final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    final JsonMapper json=JsonMapper.builder().build();
    public ClinicFacade(URI legacy) { this.legacy=legacy; }
    @QueryMapping public List<Owner> owners() {
        try {
            var response=http.send(HttpRequest.newBuilder(legacy.resolve("/owners"))
                .timeout(Duration.ofSeconds(3)).GET().build(),HttpResponse.BodyHandlers.ofInputStream());
            try(var in=response.body()){
                if(response.statusCode()!=200)throw new IllegalStateException("REST status");
                return Arrays.asList(json.readValue(bounded(in,8192),Owner[].class));
            }
        } catch(Exception e){throw new IllegalStateException("legacy owner read failed",e);}
    }
    @QueryMapping public Owner owner(@Argument String id) {
        return owners().stream().filter(o->o.id().equals(id)).findFirst().orElse(null);
    }
    // A real batch resolver. The synthetic SOAP service has a batch operation, unlike many legacy WSDLs.
    @BatchMapping(typeName="Owner",field="zone")
    public Map<Owner,String> zone(List<Owner> owners) {
        if(owners.size()>20)throw new IllegalArgumentException("batch limit");
        try {
            StringBuilder request=new StringBuilder("<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body><zones>");
            for(Owner o:owners){
                if(!o.id().matches("[A-Za-z0-9-]{1,32}"))throw new IllegalArgumentException("legacy id");
                request.append("<id>").append(o.id()).append("</id>");
            }
            request.append("</zones></s:Body></s:Envelope>");
            var response=http.send(HttpRequest.newBuilder(legacy.resolve("/zones")).timeout(Duration.ofSeconds(3))
                .header("Content-Type","text/xml; charset=utf-8").header("SOAPAction","zones")
                .POST(HttpRequest.BodyPublishers.ofString(request.toString())).build(),HttpResponse.BodyHandlers.ofInputStream());
            byte[] body;
            try(var in=response.body()){
                if(response.statusCode()!=200)throw new IllegalStateException("SOAP status");
                body=bounded(in,8192);
            }
            var factory=DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING,true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD,"");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            var doc=factory.newDocumentBuilder().parse(new ByteArrayInputStream(body));
            if(doc.getElementsByTagNameNS("*","Fault").getLength()>0)throw new IllegalStateException("SOAP fault");
            Map<String,String> zones=new HashMap<>();
            var list=doc.getElementsByTagName("zone");
            for(int i=0;i<list.getLength();i++){
                var node=(Element)list.item(i);
                if(zones.putIfAbsent(node.getAttribute("id"),node.getTextContent())!=null)throw new IllegalStateException("duplicate zone");
            }
            Map<Owner,String> result=new LinkedHashMap<>();
            for(Owner o:owners)if(zones.containsKey(o.id()))result.put(o,zones.get(o.id()));
            return result;
        }catch(Exception e){throw new IllegalStateException("legacy zone read failed",e);}
    }
    @MutationMapping public String addPet(@Argument String ownerId,@Argument String name,@Argument String birthDate){
        // No write service is connected to this facade. The separate PG lab owns write contracts.
        throw new IllegalStateException("read-only facade");
    }
    static byte[] bounded(java.io.InputStream in,int max)throws java.io.IOException{
        byte[] bytes=in.readNBytes(max+1);
        if(bytes.length>max)throw new java.io.IOException("response too large");
        return bytes;
    }
}
