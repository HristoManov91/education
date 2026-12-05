package bg.hristomanov.education.aig;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.nio.file.*;
/** Privileged CI exec harness. Not exposed as an agent tool or endpoint. */
public final class Probe {
    public static void main(String[] args) throws Exception {
        if(args.length==1&&args[0].equals("no-token")){
            if(Files.exists(Path.of("/var/run/secrets/kubernetes.io/serviceaccount/token")))
                throw new AssertionError("Unexpected token mount");
            System.out.println("NO_TOKEN");return;
        }
        var client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        var request=HttpRequest.newBuilder(URI.create(args[0])).timeout(Duration.ofSeconds(3))
                .method(args[1],HttpRequest.BodyPublishers.noBody()).build();
        try{
            var response=client.send(request,HttpResponse.BodyHandlers.ofString());
            if(args[2].equals("blocked"))throw new AssertionError("Network reachable: "+response.statusCode());
            if(response.statusCode()!=Integer.parseInt(args[2]))throw new AssertionError("Unexpected status "+response.statusCode());
            if(args.length>3&&!response.body().contains(args[3]))throw new AssertionError("Unexpected body");
            System.out.println("HTTP "+response.statusCode()+" "+response.body());
        }catch(HttpTimeoutException timeout){
            if(!args[2].equals("blocked"))throw timeout;
            System.out.println("NETWORK_TIMEOUT");
        }
    }
}
