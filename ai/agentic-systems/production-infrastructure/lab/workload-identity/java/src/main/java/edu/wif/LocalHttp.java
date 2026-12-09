package edu.wif;

import com.nimbusds.jose.util.JSONObjectUtils;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.*;

// Narrow loopback transport for trusted synthetic responses. Not a general production HTTP client.
final class LocalHttp {
    static URI requireLocal(URI uri,String path){
        if(!"http".equals(uri.getScheme())||!"127.0.0.1".equals(uri.getHost())||uri.getPort()<1
            ||uri.getRawUserInfo()!=null||uri.getRawQuery()!=null||uri.getRawFragment()!=null
            ||!path.equals(uri.getRawPath()))throw new IllegalArgumentException("unapproved fixture endpoint");
        return uri;
    }
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
        .followRedirects(HttpClient.Redirect.NEVER).build();
    private final Duration timeout;
    LocalHttp(Duration timeout){
        if(timeout.isZero()||timeout.isNegative())throw new IllegalArgumentException("timeout");
        this.timeout=timeout;
    }
    Map<String,Object> json(URI uri,Map<String,Object> data){
        var b=HttpRequest.newBuilder(uri).timeout(timeout).header("Accept","application/json");
        if(data==null)b.GET();
        else b.header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(JSONObjectUtils.toJSONString(data)));
        CompletableFuture<HttpResponse<byte[]>> future=null;
        try{
            future=http.sendAsync(b.build(),HttpResponse.BodyHandlers.ofByteArray());
            var response=future.get(Math.max(1,timeout.toMillis()),TimeUnit.MILLISECONDS);
            if(response.statusCode()!=200||response.body().length>65536)throw new Denied("exchange/issuer response denied");
            return JSONObjectUtils.parse(new String(response.body(),StandardCharsets.UTF_8));
        }catch(Denied e){throw e;}
        catch(InterruptedException e){Thread.currentThread().interrupt();throw new Denied("interrupted");}
        catch(TimeoutException e){throw new Denied("deadline");}
        catch(Exception e){throw new Denied("transport or JSON rejected");}
        finally{if(future!=null&&!future.isDone())future.cancel(true);}
    }
    static final class Denied extends RuntimeException {
        Denied(String reason){super(reason);}
    }
}
