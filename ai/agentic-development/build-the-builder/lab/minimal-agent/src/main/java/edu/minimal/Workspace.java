package edu.minimal;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import javax.tools.*;
import com.sun.source.tree.*;
import com.sun.source.util.*;

public final class Workspace implements AutoCloseable {
    // Exactly these synthetic strings may ever be written or compiled. Not a source sanitizer.
    public static final String BROKEN="public class Main { public static void main(String[] args) { System.out.println(missing); } }\n";
    public static final String FIXED="public class Main { public static void main(String[] args) { System.out.println(42); } }\n";
    public static final String WRONG="public class Main { public static void main(String[] args) { System.out.println(41); } }\n";
    private static final Set<String> CANDIDATES=Set.of(BROKEN,FIXED,WRONG);
    private final Path dir;
    private final boolean readOnly;
    private String compiled=null;
    private int executions=0;
    public Workspace(boolean readOnly)throws IOException{
        this.readOnly=readOnly;dir=Files.createTempDirectory("education-minimal-");
        Files.writeString(dir.resolve("README.txt"),"Synthetic project answer: 42\n",StandardOpenOption.CREATE_NEW);
    }
    public record Result(String status,int exitCode,String stdout,String stderr){}
    public record Action(String recipe,String source){}
    public int executions(){return executions;}
    public boolean readOnly(){return readOnly;}
    public static List<String> recipes(boolean readOnly){
        return readOnly?List.of("list","read","inspect"):List.of("list","read","inspect","write","compile","run");
    }
    public Action admit(String recipe,String source){
        if(!recipes(readOnly).contains(recipe))throw new IllegalArgumentException("unknown or unauthorized recipe");
        if("write".equals(recipe)){
            if(source==null||!CANDIDATES.contains(source))throw new IllegalArgumentException("only reviewed synthetic candidates allowed");
        }else if(source!=null)throw new IllegalArgumentException("unexpected source");
        return new Action(recipe,source);
    }
    public String fingerprint()throws IOException{
        Path p=dir.resolve("Main.java");
        return digest((Files.exists(p)?Files.readString(p):"-")+"|"+Objects.toString(compiled,"-"));
    }
    static String digest(String s){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    public Result execute(Action proposed,Duration limit)throws Exception{
        Action a=admit(proposed.recipe(),proposed.source());
        if(limit.isNegative()||limit.isZero())return new Result("deadline",-1,"","");
        executions++;
        switch(a.recipe()){
            case "write":
                compiled=null;Files.deleteIfExists(dir.resolve("Main.class"));
                Files.writeString(dir.resolve("Main.java"),a.source(),StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING);
                return new Result("ok",0,"written Main.java","");
            case "compile":
                compiled=null;Files.deleteIfExists(dir.resolve("Main.class"));
                if(!approvedSource())return new Result("denied",-1,"","missing reviewed source");
                Result c=process(dir,"\"$JAVA_HOME/bin/javac\" -proc:none -classpath . -d . Main.java",limit);
                if(c.status().equals("ok")&&Files.isRegularFile(dir.resolve("Main.class")))compiled=digest(Files.readString(dir.resolve("Main.java")));
                return c;
            case "run":
                if(!approvedSource()||compiled==null||!compiled.equals(digest(Files.readString(dir.resolve("Main.java")))))
                    return new Result("denied",-1,"","no current successful compile");
                return process(dir,"\"$JAVA_HOME/bin/java\" -cp . Main",limit);
            case "list":return process(dir,"/bin/ls -1",limit);
            case "read":return process(dir,"/bin/cat README.txt",limit);
            case "inspect":
                // Fixed compiler-only analysis; bound the caller's wait independently.
                FutureTask<String> inspection=new FutureTask<>(Workspace::semanticInspect);
                Thread.ofVirtual().start(inspection);
                try{return new Result("ok",0,inspection.get(Math.max(1,limit.toNanos()),TimeUnit.NANOSECONDS),"");}
                catch(TimeoutException e){inspection.cancel(true);return new Result("timeout",-1,"","semantic inspection deadline");}
                finally{if(!inspection.isDone())inspection.cancel(true);}
            default:throw new AssertionError("unreachable");
        }
    }
    boolean approvedSource()throws IOException{
        Path p=dir.resolve("Main.java");return Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&CANDIDATES.contains(Files.readString(p));
    }
    // Outer verifier owns the expected value; never consumes final model prose. Recompile current source.
    public boolean verify42()throws Exception{
        if(readOnly||!approvedSource())return false;
        Result compile=execute(admit("compile",null),Duration.ofSeconds(5));
        if(!compile.status().equals("ok"))return false;
        Result run=execute(admit("run",null),Duration.ofSeconds(5));
        return run.status().equals("ok")&&run.stdout().equals("42\n")&&run.stderr().isEmpty();
    }
    record Drain(String text,boolean overflow){}
    static Drain drain(InputStream in)throws IOException{
        try(in){byte[] bytes=in.readNBytes(8193);return new Drain(new String(bytes,0,Math.min(bytes.length,8192),StandardCharsets.UTF_8),bytes.length>8192);}
    }
    static void kill(Process process){
        process.descendants().forEach(p->{if(p.isAlive())p.destroyForcibly();});
        if(process.isAlive())process.destroyForcibly();
    }
    // Trusted fixed recipes only; package-private for fixture process tests, not exposed to model.
    static Result process(Path dir,String fixedScript,Duration limit)throws Exception{
        var builder=new ProcessBuilder("/bin/bash","--noprofile","--norc","-c",fixedScript).directory(dir.toFile());
        var env=builder.environment();env.clear();env.put("PATH","/usr/bin:/bin");env.put("JAVA_HOME",System.getProperty("java.home"));env.put("HOME",dir.toString());env.put("LC_ALL","C");
        Process p=builder.start();p.getOutputStream().close();long end=WireModel.deadline(limit);
        ExecutorService pool=Executors.newVirtualThreadPerTaskExecutor();
        Future<Drain> stdout=pool.submit(()->drain(p.getInputStream())),stderr=pool.submit(()->drain(p.getErrorStream()));
        Drain o=null,e=null;String status=null;
        try{
            while(true){
                if(stdout.isDone())o=stdout.get();
                if(stderr.isDone())e=stderr.get();
                if(o!=null&&o.overflow()||e!=null&&e.overflow()){status="overflow";break;}
                if(!p.isAlive()&&o!=null&&e!=null){status=p.exitValue()==0?"ok":"exit";break;}
                if(WireModel.remaining(end)==0){status="timeout";break;}
                Thread.sleep(10);
            }
            if(status.equals("timeout")||status.equals("overflow")){
                kill(p);p.waitFor(1,TimeUnit.SECONDS);
            }
            if(o==null&&stdout.isDone())o=stdout.get();
            if(e==null&&stderr.isDone())e=stderr.get();
            return new Result(status,p.isAlive()?-1:p.exitValue(),o==null?"":o.text(),e==null?"":e.text());
        }finally{
            kill(p);stdout.cancel(true);stderr.cancel(true);
            try{p.getInputStream().close();}catch(IOException ignored){}
            try{p.getErrorStream().close();}catch(IOException ignored){}
            pool.shutdownNow();
        }
    }
    // Actual compiler symbol resolution on a fixed synthetic source, no annotation processing.
    public static String semanticInspect()throws Exception{
        String code="class Alpha { void greet() {} } class Beta { void greet() {} } class Use { void call() { new Alpha().greet(); new Beta().greet(); } }";
        var file=new SimpleJavaFileObject(java.net.URI.create("string:///Symbols.java"),JavaFileObject.Kind.SOURCE){
            @Override public CharSequence getCharContent(boolean ignore){return code;}
        };
        var compiler=ToolProvider.getSystemJavaCompiler();
        try(var manager=compiler.getStandardFileManager(null,null,StandardCharsets.UTF_8)){
            var diagnostics=new DiagnosticCollector<JavaFileObject>();
            JavacTask task=(JavacTask)compiler.getTask(null,manager,diagnostics,List.of("-proc:none"),null,List.of(file));
            var units=task.parse();task.analyze();
            if(diagnostics.getDiagnostics().stream().anyMatch(d->d.getKind()==Diagnostic.Kind.ERROR))throw new IllegalStateException("semantic fixture");
            Trees trees=Trees.instance(task);List<String> owners=new ArrayList<>();
            for(var unit:units)new TreePathScanner<Void,Void>(){
                @Override public Void visitMethodInvocation(MethodInvocationTree tree,Void unused){
                    var element=trees.getElement(getCurrentPath());
                    if(element!=null&&element.getSimpleName().contentEquals("greet"))
                        owners.add(element.getEnclosingElement().getSimpleName().toString()+".greet");
                    return super.visitMethodInvocation(tree,unused);
                }
            }.scan(unit,null);
            return String.join("\n",owners)+"\n";
        }
    }
    @Override public void close()throws IOException{
        try(var walk=Files.walk(dir)){
            for(Path p:walk.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);
        }
    }
}
