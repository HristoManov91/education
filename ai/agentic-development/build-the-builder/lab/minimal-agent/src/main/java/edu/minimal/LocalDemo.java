package edu.minimal;

import java.net.URI;
import java.time.Duration;

public final class LocalDemo {
    public static void main(String[] args)throws Exception{
        if(args.length!=1)throw new IllegalArgumentException("supply exact local model identifier");
        var model=new WireModel(URI.create("http://127.0.0.1:12434/engines/v1/chat/completions"),args[0],Duration.ofSeconds(20));
        try(var workspace=new Workspace(true)){
            var agent=new Agent(model,workspace,Agent.Mode.ONE_TOOL,new Agent.Limits(8,12,32768,3,Duration.ofMinutes(2),Duration.ofSeconds(3)));
            var result=agent.run("Read README.txt using the read recipe and report the exact synthetic answer. No writes.");
            System.out.println("status="+result.status()+"; calls="+result.modelCalls()+"; dispatched="+result.dispatched());
            System.out.println("model answer (unverified): "+result.answer());
            result.ledger().forEach(System.out::println);
        }
    }
}
