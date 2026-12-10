package edu.debug.probe;

import com.sun.jdi.*;
import com.sun.jdi.connect.*;
import com.sun.jdi.event.*;
import com.sun.jdi.request.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Host-owned fixed fixture debugger; not a generic debugger or security sandbox. */
public final class DebugLab {
    private static final String TARGET="edu.debug.fixture.Target", LIB="edu.debug.lib.CatalogLibrary";
    enum Scenario { STREAM, CALLS, LOGPOINTS, DEPENDENT, RACE, STEP, STALL, BUDGET, POLICY, NO_DEBUG_INFO }
    enum Operation { OBSERVE, STOP, ATTACH, EVALUATE, SET_VALUE, HOTSWAP }
    record Grant(UUID session,UUID capability,Scenario scenario) {}
    static final class Denied extends IllegalStateException {Denied(){super("DEBUG_SCOPE_DENIED");}}
    static final class Halt extends Exception {Halt(String reason){super(reason);}}
    static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
    static String targetMode(Scenario s){return switch(s){
        case STREAM,NO_DEBUG_INFO->"stream-bug";case RACE->"race-bug";default->s.name().toLowerCase(Locale.ROOT);};}
    static Grant grant(Scenario scenario){return new Grant(UUID.randomUUID(),UUID.randomUUID(),scenario);}
    static final class Drain {
        private final ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        private volatile boolean overflow;private volatile IOException error;
        private final Thread thread;
        Drain(InputStream input){thread=Thread.ofPlatform().daemon(true).start(()->{
            try(input){byte[] b=new byte[1024];for(int n;(n=input.read(b))!=-1;){
                if(bytes.size()+n<=8192)bytes.write(b,0,n);else overflow=true;
            }}catch(IOException e){error=e;}
        });}
        String result() throws Exception {
            thread.join(2000);require(!thread.isAlive()&&!overflow&&error==null,"child stream unavailable");
            return bytes.toString(StandardCharsets.UTF_8);
        }
    }
    static final class Session implements AutoCloseable {
        private final Grant grant;
        private final VirtualMachine vm;
        private final Process child;
        private final Drain stdout,stderr;
        private final Path source;
        private final List<EventRequest> owned=new ArrayList<>();
        private BreakpointRequest dependent;
        private ThreadReference armedThread;
        private int armedId;
        private int observed;
        private boolean closed,complete;
        Session(Grant grant,Path classes,Path jar,Path source) throws Exception {
            this.grant=grant;this.source=source;
            LaunchingConnector connector=Bootstrap.virtualMachineManager().defaultConnector();
            // Fixed, owned child only. No external PID, host, port, attach or user-supplied VM command.
            var args=connector.defaultArguments();
            args.get("main").setValue(TARGET+" "+targetMode(grant.scenario()));
            args.get("suspend").setValue("true");
            String cp=classes.toAbsolutePath()+File.pathSeparator+jar.toAbsolutePath();
            require(!cp.contains("\"")&&!cp.contains("\n"),"invalid trusted fixture path");
            args.get("options").setValue("-Xmx64m -cp \""+cp+"\"");
            VirtualMachine launched;
            try{launched=connector.launch(args);}catch(VMStartException e){terminate(e.process());throw e;}
            vm=launched;child=vm.process();stdout=new Drain(child.getInputStream());stderr=new Drain(child.getErrorStream());
        }
        void authorize(Grant supplied,Operation operation){
            if(closed||!grant.equals(supplied)||(operation!=Operation.OBSERVE&&operation!=Operation.STOP))throw new Denied();
        }
        boolean alive(){return child.isAlive();}
        int observed(){return observed;}
        void stop(Grant supplied) throws Exception {authorize(supplied,Operation.STOP);close();}
        private void add(EventRequest request,int policy,String tag){
            request.setSuspendPolicy(policy);request.putProperty("tag",tag);owned.add(request);request.enable();
        }
        private void remove(EventRequest request){vm.eventRequestManager().deleteEventRequest(request);owned.remove(request);}
        private void cleanupRequests(){
            vm.eventRequestManager().deleteEventRequests(List.copyOf(owned));owned.clear();
            var manager=vm.eventRequestManager();
            require(manager.breakpointRequests().isEmpty()&&manager.classPrepareRequests().isEmpty()
                &&manager.methodEntryRequests().isEmpty()&&manager.stepRequests().isEmpty(),"request cleanup failed");
            System.out.println("EVIDENCE requests=0");
        }
        private Location entry(ReferenceType type,String name){
            var methods=type.methodsByName(name);require(methods.size()==1,"missing or ambiguous method");return methods.getFirst().location();
        }
        private Location marker(ReferenceType type,String name,String marker) throws Exception {
            var lines=Files.readAllLines(source);int line=0;
            for(int i=0;i<lines.size();i++)if(lines.get(i).endsWith("// "+marker)){require(line==0,"duplicate marker");line=i+1;}
            require(line>0,"missing marker");
            return type.locationsOfLine(line).stream().filter(l->l.method().name().equals(name)).findFirst().orElseThrow();
        }
        private BreakpointRequest breakpoint(Location loc,int policy,String tag){
            var request=vm.eventRequestManager().createBreakpointRequest(loc);add(request,policy,tag);return request;
        }
        private void prepared(ReferenceType type) throws Exception {
            breakpoint(entry(type,"finish"),EventRequest.SUSPEND_ALL,"finish");
            switch(grant.scenario()){
                case STREAM,NO_DEBUG_INFO->{
                    try{breakpoint(marker(type,"parseOffer","BP_PRICE"),EventRequest.SUSPEND_EVENT_THREAD,"price");}
                    catch(AbsentInformationException e){throw new Halt("DEBUG_INFO_MISSING");}
                }
                case DEPENDENT->breakpoint(entry(type,"step4"),EventRequest.SUSPEND_EVENT_THREAD,"arm");
                case RACE->breakpoint(marker(type,"checkThenAdd","BP_RACE"),EventRequest.SUSPEND_EVENT_THREAD,"race");
                case STEP->breakpoint(marker(type,"stepExample","BP_STEP"),EventRequest.SUSPEND_EVENT_THREAD,"step-before");
                case STALL,BUDGET->breakpoint(entry(type,"stall"),EventRequest.SUSPEND_EVENT_THREAD,"stall");
                default->{}
            }
        }
        private Value local(StackFrame frame,String fixedName) throws Exception {
            var variable=frame.visibleVariableByName(fixedName);require(variable!=null,"debug locals unavailable");return frame.getValue(variable);
        }
        private void hit(BreakpointEvent event,int policy) throws Exception {
            String tag=(String)event.request().getProperty("tag");
            if(tag.equals("finish")){
                require(policy==EventRequest.SUSPEND_ALL,"wrong finish suspension");cleanupRequests();complete=true;
                System.out.println("EVIDENCE suspend=ALL");return;
            }
            require(policy==EventRequest.SUSPEND_EVENT_THREAD,"wrong observation suspension");
            var thread=event.thread();var frame=thread.frame(0);
            switch(tag){
                case "price"->{
                    String name=((StringReference)local(frame,"name")).value();
                    require(Set.of("keyboard","headphones","monitor","mouse").contains(name),"unexpected fixture value");
                    var price=(ObjectReference)local(frame,"price");
                    require(price.referenceType().name().equals("java.math.BigDecimal"),"unexpected type");
                    // Pinned HotSpot implementation observation, not a public BigDecimal field API.
                    var scale=price.referenceType().fieldByName("scale");require(scale!=null,"scale field missing");
                    int value=((IntegerValue)price.getValue(scale)).value();
                    System.out.println("EVIDENCE price="+name+":"+value);
                }
                case "arm"->{
                    require(dependent==null,"already armed");armedThread=thread;
                    armedId=((IntegerValue)frame.getArgumentValues().getFirst()).value();
                    dependent=vm.eventRequestManager().createBreakpointRequest(entry(event.location().declaringType(),"output"));
                    dependent.addThreadFilter(thread);dependent.addCountFilter(1);
                    add(dependent,EventRequest.SUSPEND_EVENT_THREAD,"dependent");
                    System.out.println("EVIDENCE arm="+armedId);
                }
                case "dependent"->{
                    int id=((IntegerValue)frame.getArgumentValues().getFirst()).value();
                    require(armedThread.equals(thread)&&id==armedId,"unrelated execution path");
                    System.out.println("EVIDENCE dependent="+id+":same-thread");remove(dependent);dependent=null;armedThread=null;
                }
                case "race"->{
                    require(Set.of("race-a","race-b").contains(thread.name()),"unexpected thread");
                    boolean missing=((BooleanValue)local(frame,"missing")).value();
                    System.out.println("EVIDENCE race="+thread.name()+":"+missing);
                }
                case "step-before"->{
                    System.out.println("EVIDENCE step-before="+((IntegerValue)local(frame,"value")).value());
                    remove(event.request());var step=vm.eventRequestManager().createStepRequest(thread,StepRequest.STEP_LINE,StepRequest.STEP_OVER);
                    step.addCountFilter(1);add(step,EventRequest.SUSPEND_EVENT_THREAD,"step-after");
                }
                case "stall"->System.out.println("EVIDENCE stalled");
                default->throw new IllegalStateException("unrecognized owned breakpoint");
            }
        }
        private void method(MethodEntryEvent event,int policy) throws Exception {
            if(!event.method().name().equals("quote"))return;
            require(event.method().declaringType().name().equals(LIB),"unexpected library method");
            if(grant.scenario()==Scenario.LOGPOINTS){
                require(policy==EventRequest.SUSPEND_NONE,"wrong logpoint policy");
                // No frame/locals inspection for unsuspended event; location only.
                System.out.println("EVIDENCE logpoint=quote:NONE");return;
            }
            require(policy==EventRequest.SUSPEND_EVENT_THREAD,"wrong method policy");
            var thread=event.thread();int units=((IntegerValue)thread.frame(0).getArgumentValues().getFirst()).value();
            List<String> frames=new ArrayList<>();
            for(StackFrame f:thread.frames()){
                if(f.location().declaringType().name().equals(TARGET)){
                    String name=f.location().method().name();if(Set.of("direct","reflective","viaProxy").contains(name))frames.add(name);
                }
            }
            require(frames.size()==1,"missing unique fixture caller");
            System.out.println("EVIDENCE call="+frames.getFirst()+":"+units);
        }
        void observe(Grant supplied) throws Exception {
            authorize(supplied,Operation.OBSERVE);
            var manager=vm.eventRequestManager();
            var prepare=manager.createClassPrepareRequest();prepare.addClassFilter(TARGET);
            add(prepare,EventRequest.SUSPEND_ALL,"prepare");
            if(grant.scenario()==Scenario.CALLS||grant.scenario()==Scenario.LOGPOINTS){
                var method=manager.createMethodEntryRequest();method.addClassFilter(LIB);
                add(method,grant.scenario()==Scenario.LOGPOINTS?EventRequest.SUSPEND_NONE:EventRequest.SUSPEND_EVENT_THREAD,"method");
            }
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(grant.scenario()==Scenario.STALL?4:15);
            int eventLimit=grant.scenario()==Scenario.BUDGET?2:128;
            boolean done=false;
            while(!done){
                long left=deadline-System.nanoTime();if(left<=0)throw new Halt("DEADLINE");
                EventSet events=vm.eventQueue().remove(Math.max(1,TimeUnit.NANOSECONDS.toMillis(left)));
                if(events==null)throw new Halt("DEADLINE");
                boolean handled=false;
                try{
                    for(Event event:events){
                        if(++observed>eventLimit){System.out.println("EVIDENCE budget="+eventLimit);throw new Halt("EVENT_BUDGET");}
                        if(event instanceof ClassPrepareEvent e){prepared(e.referenceType());remove(e.request());}
                        else if(event instanceof BreakpointEvent e)hit(e,events.suspendPolicy());
                        else if(event instanceof MethodEntryEvent e)method(e,events.suspendPolicy());
                        else if(event instanceof StepEvent e){
                            require(events.suspendPolicy()==EventRequest.SUSPEND_EVENT_THREAD,"wrong step suspension");
                            require(e.location().declaringType().name().equals(TARGET)&&e.location().method().name().equals("stepExample"),"unexpected step");
                            System.out.println("EVIDENCE step-after="+((IntegerValue)local(e.thread().frame(0),"value")).value());remove(e.request());
                        }
                        else if(event instanceof VMDeathEvent||event instanceof VMDisconnectEvent)done=true;
                    }
                    handled=true;
                } finally{if(handled){try{events.resume();}catch(VMDisconnectedException ignored){}}}
            }
            require(complete,"missing completion breakpoint");
            require(child.waitFor(3,TimeUnit.SECONDS)&&child.exitValue()==0,"child failed");
            require(stderr.result().isEmpty(),"unexpected child stderr");
            System.out.print(stdout.result());
        }
        @Override public void close() throws Exception {
            if(closed)return;closed=true;
            // On failure, stop the owned child before detaching; never resume uncontrolled work.
            try{terminate(child);}finally{try{vm.dispose();}catch(VMDisconnectedException ignored){}}
            require(!child.isAlive(),"child still alive");System.out.println("EVIDENCE cleanup=child-exited");
        }
    }
    static void terminate(Process p) throws Exception {
        if(p!=null&&p.isAlive()){p.destroyForcibly();require(p.waitFor(3,TimeUnit.SECONDS),"owned child did not exit");}
    }
    static void denied(Runnable action){try{action.run();throw new AssertionError("unexpected grant");}catch(Denied expected){}}
    public static void main(String[] args) throws Exception {
        Scenario scenario=Scenario.valueOf(args[0]);Grant permit=grant(scenario);
        try(var session=new Session(permit,Path.of(args[1]),Path.of(args[2]),Path.of(args[3]))){
            if(scenario==Scenario.POLICY){
                var foreign=grant(scenario);
                try{session.observe(foreign);throw new AssertionError("foreign observe accepted");}catch(Denied expected){}
                try{session.stop(foreign);throw new AssertionError("foreign stop accepted");}catch(Denied expected){}
                for(Operation op:List.of(Operation.ATTACH,Operation.EVALUATE,Operation.SET_VALUE,Operation.HOTSWAP))denied(()->session.authorize(permit,op));
                require(session.alive()&&session.observed()==0,"denial changed child state");
                System.out.println("EVIDENCE policy=foreign-and-mutation-denied");session.stop(permit);
                denied(()->session.authorize(permit,Operation.OBSERVE));System.out.println("EVIDENCE policy=closed-denied");
            }else{
                try{session.observe(permit);require(scenario!=Scenario.STALL&&scenario!=Scenario.BUDGET&&scenario!=Scenario.NO_DEBUG_INFO,"expected stop");}
                catch(Halt e){
                    require((scenario==Scenario.STALL&&e.getMessage().equals("DEADLINE"))
                        ||(scenario==Scenario.BUDGET&&e.getMessage().equals("EVENT_BUDGET"))
                        ||(scenario==Scenario.NO_DEBUG_INFO&&e.getMessage().equals("DEBUG_INFO_MISSING")),"unexpected halt");
                    System.out.println("EVIDENCE stopped="+e.getMessage());
                }
            }
        }
    }
}
