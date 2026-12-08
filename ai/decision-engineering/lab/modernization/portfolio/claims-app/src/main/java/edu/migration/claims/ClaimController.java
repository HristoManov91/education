package edu.migration.claims;
import edu.migration.shared.Claim;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
@RestController @RequestMapping("/claims")
public class ClaimController {
    private final ClaimService service;
    public ClaimController(ClaimService service){this.service=service;}
    @PostMapping public Map<String,Object> create(@RequestParam("cents") long cents,
        @RequestParam("partner") boolean partner,@RequestParam(name="fail",defaultValue="false") boolean fail){
        if(cents<0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        // fail is a synthetic negative control, never expose this in a real API.
        return view(service.create(cents,partner,fail));
    }
    @GetMapping("/{id}") public Map<String,Object> read(@PathVariable("id") long id){
        Claim claim=service.find(id);
        if(claim==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return view(claim);
    }
    private static Map<String,Object> view(Claim c){
        Map<String,Object> body=new LinkedHashMap<>();
        body.put("id",c.getId());body.put("amountCents",c.getAmountCents());
        body.put("partner",c.isPartner());body.put("decision",c.getDecision());return body;
    }
}
